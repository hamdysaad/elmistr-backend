package com.elmistr.backend.services

import com.elmistr.backend.entities.TeachingSession
import com.elmistr.backend.enums.SessionStatus
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.TeacherPriceRepository
import com.elmistr.backend.repositories.TeachingSessionRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.CreateSessionRequest
import com.elmistr.backend.requests.UpdateSessionRequest
import com.elmistr.backend.repositories.getId
import com.elmistr.backend.repositories.getIdOrNull
import com.elmistr.backend.responses.GroupOption
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SessionDetailsResponse
import com.elmistr.backend.responses.SessionResponse
import com.elmistr.backend.responses.SessionStudentResponse
import com.elmistr.backend.responses.toResponse
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Sort
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.util.UUID

/** A teacher's own sessions. Another teacher's are "not found". */
@Service
@Transactional
class TeachingSessionService(
	private val sessions: TeachingSessionRepository,
	private val users: UserRepository,
	private val prices: TeacherPriceRepository,
	private val jdbc: JdbcClient,
) : BaseService() {

	@Transactional(readOnly = true)
	fun list(teacherId: UUID): List<SessionResponse> = sessions.findByTeacherIdOrderByStartDateDesc(teacherId).map { it.toResponse() }

	@Transactional(readOnly = true)
	fun listForAdmin(teacherId: UUID): List<SessionResponse> {
		if (!users.existsById(teacherId)) throw NotFoundException(ErrorCode.USER_NOT_FOUND)
		return list(teacherId)
	}

	@Transactional(readOnly = true)
	fun get(teacherId: UUID, id: UUID): SessionDetailsResponse {
		val session = find(teacherId, id)
		val prices = prices.findByUserId(teacherId).associateBy { it.grade to it.place }
		return SessionDetailsResponse(session.toResponse(), session.groups.map { it.toResponse(prices[it.grade to it.place]) })
	}

	fun create(teacherId: UUID, request: CreateSessionRequest): SessionResponse {
		lock(teacherId)
		requireFree(teacherId, null, request.startDate, request.endDate)
		return sessions.saveAndFlush(TeachingSession(teacherId, request.startDate, request.endDate)).toResponse()
	}

	fun update(teacherId: UUID, id: UUID, request: UpdateSessionRequest): SessionResponse {
		val session = findOpen(teacherId, id)
		val start = request.startDate ?: session.startDate
		val end = request.endDate ?: session.endDate
		requireFree(teacherId, id, start, end)
		if (session.groups.any { group -> group.slots.any { slot -> slot.onlyOn?.let { it < start || it > end } == true } }) {
			throw BadRequestException(ErrorCode.INVALID_SLOT)
		}
		session.startDate = start
		session.endDate = end
		return session.toResponse()
	}

	fun delete(teacherId: UUID, id: UUID) {
		val session = findOpen(teacherId, id)
		if (session.groups.isNotEmpty()) throw ConflictException(ErrorCode.SESSION_HAS_GROUPS)
		session.markDeleted()
	}

	/**
	 * For changing a session or anything in it. Locks the teacher, so two changes at once cannot both take the last seat
	 * or the same time. It must be the first thing a transaction reads, or it may not see what the other one changed.
	 */
	fun findOpen(teacherId: UUID, id: UUID): TeachingSession {
		lock(teacherId)
		return find(teacherId, id).also(::requireOpen)
	}

	fun lock(teacherId: UUID) = users.findLockedById(teacherId).orNotFound(ErrorCode.USER_NOT_FOUND)

	fun requireOpen(session: TeachingSession) {
		if (session.status() == SessionStatus.SAVED) throw ConflictException(ErrorCode.SESSION_ENDED)
	}

	/**
	 * The teacher's students in order of name, each with their group in this session. With [grade], only those who study
	 * in it or have not said what they study. With [inGroup], only those who are, or are not, in a group.
	 */
	@Transactional(readOnly = true)
	fun students(
		teacherId: UUID, id: UUID, search: String?, grade: String?, inGroup: Boolean?, page: Int, size: Int,
	): PageResponse<SessionStudentResponse> {
		find(teacherId, id)
		val pageable = pageOf(page, size, null, emptyMap(), Sort.unsorted())
		fun groupOf(column: String) = """
			left join (
				select gs.$column as student_id, g.id as group_id, g.name as group_name
				from group_students gs join teaching_groups g on g.id = gs.group_id where g.session_id = :session and gs.left_at is null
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
		val params = mapOf("teacher" to teacherId.toString(), "session" to id.toString(), "search" to search.orEmpty().trim().lowercase()) +
			(grade?.let { mapOf("grade" to it) } ?: emptyMap())
		val total = jdbc.sql("select count(*) $matching").params(params).query(Long::class.java).single()
		val found = jdbc.sql("select * $matching order by name, kind, id limit :size offset :offset")
			.params(params).param("size", size).param("offset", pageable.offset).query { row, _ ->
				val groupId = row.getIdOrNull("group_id")
				SessionStudentResponse(
					StudentKind.valueOf(row.getString("kind")), row.getId("id"), row.getString("name"), row.getString("grade"),
					groupId?.let { GroupOption(it, row.getString("group_name")) },
				)
			}.list()
		return PageImpl(found, pageable, total).toResponse()
	}

	private fun find(teacherId: UUID, id: UUID): TeachingSession = sessions.findByIdAndTeacherId(id, teacherId).orNotFound(ErrorCode.SESSION_NOT_FOUND)

	private fun requireFree(teacherId: UUID, id: UUID?, start: LocalDate, end: LocalDate) {
		if (end <= start) throw BadRequestException(ErrorCode.INVALID_SESSION_DATES)
		if (end < TeachingSession.today()) throw BadRequestException(ErrorCode.SESSION_IN_PAST)
		val others = sessions.findByTeacherIdOrderByStartDateDesc(teacherId).filter { it.id != id }
		if (others.any { it.startDate <= end && start <= it.endDate }) throw ConflictException(ErrorCode.SESSION_OVERLAP)
	}
}
