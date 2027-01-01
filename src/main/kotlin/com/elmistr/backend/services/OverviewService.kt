package com.elmistr.backend.services

import com.elmistr.backend.entities.Center
import com.elmistr.backend.entities.GroupSession
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.SeasonStatus
import com.elmistr.backend.enums.SessionStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.GroupSessionRepository
import com.elmistr.backend.repositories.SeasonRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.responses.GroupOverviewResponse
import com.elmistr.backend.responses.GroupTeacher
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SeasonOverviewResponse
import com.elmistr.backend.responses.SessionDetailsResponse
import com.elmistr.backend.responses.SessionOverviewResponse
import com.elmistr.backend.responses.toDetails
import com.elmistr.backend.responses.toGroupCenter
import com.elmistr.backend.responses.toOption
import com.elmistr.backend.responses.toResponse
import jakarta.persistence.criteria.CriteriaBuilder
import jakarta.persistence.criteria.Path
import jakarta.persistence.criteria.Predicate
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Which groups to list. What is null is not looked at. [search] is part of the name of the group or its teacher. */
data class GroupListFilter(val search: String?, val seasonId: UUID?, val grade: String?, val status: SeasonStatus?)

/** The same for sessions. [from] and [to] are the first and last day. */
data class SessionListFilter(val search: String?, val seasonId: UUID?, val grade: String?, val status: SessionStatus?, val from: LocalDate?, val to: LocalDate?)

/** The groups and sessions of all teachers together. With a `centerId`, only those that meet at that center, and with a
 * `teacherId` only those of that teacher, who needs a plan to see those of an old season. */
@Service
@Transactional(readOnly = true)
class OverviewService(
	private val groups: TeachingGroupRepository,
	private val sessions: GroupSessionRepository,
	private val seasons: SeasonRepository,
	private val users: UserRepository,
	private val groupService: TeachingGroupService,
	private val progress: ProgressService,
	private val plans: PlanService,
) : BaseService() {

	/** Those that have such groups, to filter by. The latest first. With an [id], only that one. */
	fun seasons(id: UUID?, search: String?, page: Int, size: Int, centerId: UUID? = null, teacherId: UUID? = null): PageResponse<SeasonOverviewResponse> {
		if (page < 0 || size !in 1..100) throw BadRequestException(ErrorCode.INVALID_PAGE)
		val found = seasons.findWithGroups(id, search.orEmpty().trim().lowercase(), centerId, teacherId, Season.today().takeUnless { mayOpenOld(teacherId) }, PageRequest.of(page, size))
		val owners = users.findAllById(found.content.mapNotNull { it.teacherId }.distinct()).associateBy { it.id }
		return found.map { season ->
			SeasonOverviewResponse(season.toOption(), season.center?.toGroupCenter(), owners[season.teacherId]?.let { GroupTeacher(it.requireId(), it.fullName) })
		}.toResponse()
	}

	/** Those of the latest season first. */
	fun groups(filter: GroupListFilter, page: Int, size: Int, sort: String?, centerId: UUID? = null, teacherId: UUID? = null): PageResponse<GroupOverviewResponse> {
		val withOld = mayOpenOld(teacherId)
		val wanted = Specification<TeachingGroup> { group, _, sql ->
			val end = group.get<Season>("season").get<LocalDate>("endDate")
			sql.allOf(
				sql.matches(group, filter.search),
				teacherId?.let { sql.equal(group.get<User>("teacher").get<UUID>("id"), it) },
				if (withOld) null else sql.or(sql.isNull(group.get<Season>("season").get<UUID>("teacherId")), sql.greaterThanOrEqualTo(end, Season.today())),
				centerId?.let { sql.meetsAt(group, it) },
				filter.seasonId?.let { sql.isIn(group, it) },
				filter.grade?.let { sql.equal(group.get<String>("grade"), it) },
				filter.status?.let { if (it == SeasonStatus.OPEN) sql.greaterThanOrEqualTo(end, Season.today()) else sql.lessThan(end, Season.today()) },
			)
		}
		val found = groups.findAll(wanted, pageOf(page, size, sort, mapOf("name" to listOf("name")), Sort.by(Sort.Order.desc("season.startDate"), Sort.Order.asc("name"))))
		val held = progress.of(found.content).second.associate { it.groupId to it.progress }
		return found.map { group ->
			val season = group.season
			GroupOverviewResponse(
				group.toResponse(groupService.priceOf(group)), season.toOption(),
				season.center?.toGroupCenter(), held.getValue(group.requireId()),
			)
		}.toResponse()
	}

	/** The latest first. */
	fun sessions(filter: SessionListFilter, page: Int, size: Int, centerId: UUID? = null): PageResponse<SessionOverviewResponse> {
		val wanted = Specification<GroupSession> { session, _, sql ->
			val group = session.get<TeachingGroup>("teachingGroup")
			val date = session.get<LocalDate>("sessionDate")
			val ended = session.get<Instant>("endedAt")
			sql.allOf(
				sql.matches(group, filter.search),
				centerId?.let { sql.meetsAt(group, it) },
				filter.seasonId?.let { sql.isIn(group, it) },
				filter.grade?.ifBlank { null }?.let { sql.equal(group.get<String>("grade"), it) },
				filter.status?.let { if (it == SessionStatus.RUNNING) sql.isNull(ended) else sql.isNotNull(ended) },
				filter.from?.let { sql.greaterThanOrEqualTo(date, it) },
				filter.to?.let { sql.lessThanOrEqualTo(date, it) },
			)
		}
		return sessions.findAll(wanted, pageOf(page, size, null, emptyMap(), Sort.by(Sort.Direction.DESC, "sessionDate", "startMinute"))).map {
			val teacher = it.teachingGroup.teacher
			SessionOverviewResponse(it.toResponse(), GroupTeacher(teacher.requireId(), teacher.fullName))
		}.toResponse()
	}

	fun sessionAt(centerId: UUID, id: UUID): SessionDetailsResponse = sessions.findAt(id, centerId).orNotFound(ErrorCode.SESSION_NOT_FOUND).toDetails()

	private fun mayOpenOld(teacherId: UUID?) = teacherId == null || plans.canOpenOldSeasons(teacherId)

	private fun CriteriaBuilder.allOf(vararg conditions: Predicate?): Predicate = and(*listOfNotNull(*conditions).toTypedArray())

	private fun CriteriaBuilder.meetsAt(group: Path<TeachingGroup>, centerId: UUID): Predicate = equal(group.get<Center>("center").get<UUID>("id"), centerId)

	private fun CriteriaBuilder.isIn(group: Path<TeachingGroup>, seasonId: UUID): Predicate = equal(group.get<Season>("season").get<UUID>("id"), seasonId)

	private fun CriteriaBuilder.matches(group: Path<TeachingGroup>, search: String?): Predicate? {
		val text = search?.trim()?.lowercase()?.ifEmpty { null } ?: return null
		val teacher = group.get<User>("teacher")
		val fullName = concat(concat(teacher.get("firstName"), " "), teacher.get<String>("lastName"))
		return or(*listOf(group.get<String>("name"), fullName).map { greaterThan(locate(lower(it), text), 0) }.toTypedArray())
	}
}
