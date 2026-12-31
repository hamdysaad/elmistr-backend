package com.elmistr.backend.services

import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.TeacherPrice
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.enums.SeasonStatus
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.GroupSessionRepository
import com.elmistr.backend.repositories.GroupSlotRepository
import com.elmistr.backend.repositories.TeacherPriceRepository
import com.elmistr.backend.repositories.SeasonRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.CreateSeasonRequest
import com.elmistr.backend.requests.UpdateSeasonRequest
import com.elmistr.backend.repositories.getId
import com.elmistr.backend.repositories.getIdOrNull
import com.elmistr.backend.responses.GroupOption
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SeasonDetailsResponse
import com.elmistr.backend.responses.SeasonResponse
import com.elmistr.backend.responses.SeasonStudentResponse
import com.elmistr.backend.responses.toResponse
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Sort
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.util.UUID

/**
 * The seasons of a teacher: their own, and those of centers where they teach a group, which they can only read and which show
 * only their groups. Anyone else's are "not found". What a center does with its own is in [CenterSeasonService].
 */
@Service
@Transactional
class SeasonService(
	private val seasons: SeasonRepository,
	private val users: UserRepository,
	private val prices: TeacherPriceRepository,
	private val sessions: GroupSessionRepository,
	private val groups: TeachingGroupRepository,
	private val slots: GroupSlotRepository,
	private val progress: ProgressService,
	private val plans: PlanService,
	private val jdbc: JdbcClient,
) : BaseService() {

	@Transactional(readOnly = true)
	fun list(teacherId: UUID): List<SeasonResponse> = seasons.findOfTeacher(teacherId).map { it.toResponse(it.groupsOf(teacherId)) }

	@Transactional(readOnly = true)
	fun listForAdmin(teacherId: UUID): List<SeasonResponse> {
		if (!users.existsById(teacherId)) throw NotFoundException(ErrorCode.USER_NOT_FOUND)
		return list(teacherId)
	}

	/** With [byTeacher], one that has ended needs a plan. */
	@Transactional(readOnly = true)
	fun get(teacherId: UUID, id: UUID, byTeacher: Boolean = false): SeasonDetailsResponse {
		val season = find(teacherId, id)
		if (byTeacher) plans.requireMayOpen(season)
		val prices = prices.findByUserId(teacherId).associateBy { it.grade to it.place }
		val groups = season.groupsOf(teacherId)
		return details(season, groups) { prices[it.grade to it.place] }
	}

	fun details(season: Season, groups: List<TeachingGroup>, priceOf: (TeachingGroup) -> TeacherPrice?): SeasonDetailsResponse {
		val (all, each) = progress.of(groups)
		return SeasonDetailsResponse(season.toResponse(groups), groups.map { it.toResponse(priceOf(it)) }, all, each)
	}

	fun create(teacherId: UUID, request: CreateSeasonRequest): SeasonResponse {
		lock(teacherId)
		return add(Season(teacherId, request.startDate, request.endDate))
	}

	fun update(teacherId: UUID, id: UUID, request: UpdateSeasonRequest): SeasonResponse = change(findOpen(teacherId, id), request)

	fun delete(teacherId: UUID, id: UUID) {
		remove(findOpen(teacherId, id))
	}

	/** Its owner must be locked. The same goes for the two below. */
	fun add(season: Season): SeasonResponse {
		requireFree(season, season.startDate, season.endDate)
		return seasons.saveAndFlush(season).toResponse()
	}

	/** The teachers of its groups must be locked too. */
	fun change(season: Season, request: UpdateSeasonRequest): SeasonResponse {
		val start = request.startDate ?: season.startDate
		val end = request.endDate ?: season.endDate
		requireFree(season, start, end)
		val planned = season.groups.flatMap { it.slots } + slots.findBySeasonIdAndGroupIdIsNull(season.requireId())
		if (planned.any { slot -> slot.onlyOn?.let { it < start || it > end } == true }) {
			throw BadRequestException(ErrorCode.INVALID_SLOT)
		}
		if (sessions.existsBefore(season.requireId(), start)) throw ConflictException(ErrorCode.SEASON_HAS_SESSIONS)
		// With new dates it can meet another season, where a teacher has a group at the same time.
		for (group in season.groups) requireNoClash(group, group.slots, start, end)
		season.startDate = start
		season.endDate = end
		return season.toResponse()
	}

	fun remove(season: Season) {
		if (season.groups.isNotEmpty()) throw ConflictException(ErrorCode.SEASON_HAS_GROUPS)
		season.markDeleted()
	}

	/**
	 * For changing a season or anything in it. Locks the teacher, so two changes at once cannot both take the last seat
	 * or the same time. It must be the first thing a transaction reads, or it may not see what the other one changed.
	 */
	fun findOpen(teacherId: UUID, id: UUID): Season {
		lock(teacherId)
		return find(teacherId, id).also {
			requireOwn(it)
			requireOpen(it)
		}
	}

	/** Before any teacher, so two changes at once cannot wait for each other. Reads nothing else, for the reason above. */
	fun lockCenter(centerId: UUID) {
		jdbc.sql("select id from centers where id = ? and deleted_at is null for update").param(centerId.toString()).query(String::class.java).optional()
			.orElseThrow { NotFoundException(ErrorCode.CENTER_NOT_FOUND) }
	}

	/** Not one of a center. */
	fun findOwn(teacherId: UUID, id: UUID): Season = find(teacherId, id).also(::requireOwn)

	fun lock(teacherId: UUID) = users.findLockedById(teacherId).orNotFound(ErrorCode.USER_NOT_FOUND)

	/** For a teacher, who cannot change the season of a center. */
	fun requireOwn(season: Season) {
		if (season.center != null) throw ConflictException(ErrorCode.SEASON_OF_CENTER)
	}

	fun requireOpen(season: Season) {
		if (season.status() == SeasonStatus.SAVED) throw ConflictException(ErrorCode.SEASON_ENDED)
	}

	/**
	 * The teacher's students in order of name, each with their group in this season. With [grade], only those who study
	 * in it or have not said what they study. With [inGroup], only those who are, or are not, in a group.
	 */
	@Transactional(readOnly = true)
	fun students(
		teacherId: UUID, id: UUID, search: String?, grade: String?, inGroup: Boolean?, page: Int, size: Int,
	): PageResponse<SeasonStudentResponse> {
		plans.requireMayOpen(find(teacherId, id))
		val pageable = pageOf(page, size, null, emptyMap(), Sort.unsorted())
		fun groupOf(column: String) = """
			left join (
				select gs.$column as student_id, g.id as group_id, g.name as group_name
				from group_students gs join teaching_groups g on g.id = gs.group_id where g.season_id = :season and g.teacher_id = :teacher and gs.left_at is null
			) s on s.student_id = m.$column
		"""
		val conditions = listOfNotNull(
			"locate(:search, lower(name)) > 0",
			grade?.let { "(grade = :grade or grade is null)" },
			inGroup?.let { if (it) "group_id is not null" else "group_id is null" },
		).joinToString(" and ")
		val matching = """
			from (
				select 'USER' as kind, u.id as id, trim(concat(u.first_name, ' ', u.last_name)) as name, u.grade as grade, s.group_id, s.group_name
				from user_teachers m join users u on u.id = m.user_id ${groupOf("user_id")} where m.teacher_id = :teacher
				union all
				select 'CHILD', c.id, trim(concat(c.first_name, ' ', c.last_name)), c.grade, s.group_id, s.group_name
				from child_teachers m join children c on c.id = m.child_id and c.deleted_at is null ${groupOf("child_id")} where m.teacher_id = :teacher
			) found where $conditions
		"""
		val params = mapOf("teacher" to teacherId.toString(), "season" to id.toString(), "search" to search.orEmpty().trim().lowercase()) +
			(grade?.let { mapOf("grade" to it) } ?: emptyMap())
		val total = jdbc.sql("select count(*) $matching").params(params).query(Long::class.java).single()
		val found = jdbc.sql("select * $matching order by name, kind, id limit :size offset :offset")
			.params(params).param("size", size).param("offset", pageable.offset).query { row, _ ->
				val groupId = row.getIdOrNull("group_id")
				SeasonStudentResponse(
					StudentKind.valueOf(row.getString("kind")), row.getId("id"), row.getString("name"), row.getString("grade"),
					groupId?.let { GroupOption(it, row.getString("group_name")) },
				)
			}.list()
		return PageImpl(found, pageable, total).toResponse()
	}

	/** The group of the same teacher that already meets at the time of one of these [slots], in any season during these dates. */
	fun findClash(group: TeachingGroup, slots: Collection<GroupSlot>, start: LocalDate, end: LocalDate): TeachingGroup? =
		findClash(group.teacher.requireId(), slots, start, end) { it === group }

	/** Looks past the groups that are [ignored]. */
	fun findClash(teacherId: UUID, slots: Collection<GroupSlot>, start: LocalDate, end: LocalDate, ignored: (TeachingGroup) -> Boolean): TeachingGroup? =
		groups.findOfTeacherBetween(teacherId, start, end).filterNot(ignored).find { other ->
			val both = maxOf(start, other.season.startDate)..minOf(end, other.season.endDate)
			other.slots.any { theirs -> slots.any { it.overlaps(theirs) && listOfNotNull(it.onlyOn, theirs.onlyOn).all { date -> date in both } } }
		}

	/** A center must not find out what its teacher does elsewhere, so it only gets the name of a group that meets there. */
	fun requireNoClash(group: TeachingGroup, slots: Collection<GroupSlot>, start: LocalDate, end: LocalDate) {
		val clash = findClash(group, slots, start, end) ?: return
		val center = group.season.center
		if (center != null && clash.center?.id != center.id) throw ConflictException(ErrorCode.TEACHER_BUSY)
		throw ConflictException(ErrorCode.SLOT_TAKEN, clash.name)
	}

	/** Those of the same owner, without this one. */
	fun others(season: Season): List<Season> = when (val teacherId = season.teacherId) {
		null -> seasons.findByCenterIdOrderByStartDateDesc(checkNotNull(season.center).requireId())
		else -> seasons.findByTeacherIdOrderByStartDateDesc(teacherId)
	}.filter { it !== season }

	private fun find(teacherId: UUID, id: UUID): Season = seasons.findOfTeacher(teacherId).find { it.id == id }.orNotFound(ErrorCode.SEASON_NOT_FOUND)

	private fun requireFree(season: Season, start: LocalDate, end: LocalDate) {
		if (end <= start) throw BadRequestException(ErrorCode.INVALID_SEASON_DATES)
		if (end < Season.today()) throw BadRequestException(ErrorCode.SEASON_IN_PAST)
		if (others(season).any { it.startDate <= end && start <= it.endDate }) throw ConflictException(ErrorCode.SEASON_OVERLAP)
	}
}
