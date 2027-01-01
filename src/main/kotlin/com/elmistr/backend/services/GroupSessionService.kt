package com.elmistr.backend.services

import com.elmistr.backend.entities.GroupSession
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.SessionStudent
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.Attendance
import com.elmistr.backend.enums.Behavior
import com.elmistr.backend.enums.SessionStatus
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.GroupSessionRepository
import com.elmistr.backend.repositories.SessionStudentRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.AttendanceRequest
import com.elmistr.backend.requests.BehaviorRequest
import com.elmistr.backend.requests.HomeworkRequest
import com.elmistr.backend.requests.QuizRequest
import com.elmistr.backend.requests.ReportRequest
import com.elmistr.backend.requests.StartSessionRequest
import com.elmistr.backend.responses.AttendanceResponse
import com.elmistr.backend.responses.GroupCenter
import com.elmistr.backend.responses.GroupOption
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SessionDetailsResponse
import com.elmistr.backend.responses.SessionResponse
import com.elmistr.backend.responses.StudentSessionResponse
import com.elmistr.backend.responses.TodaySessionResponse
import com.elmistr.backend.responses.minuteOfDay
import com.elmistr.backend.responses.oneDecimal
import com.elmistr.backend.responses.toDetails
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.responses.toTeacherOption
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Which sessions to list. What is null is not looked at. [search] is part of the name of the group. [from] and [to] are the first and last day. */
data class SessionFilter(
	val seasonId: UUID? = null, val groupId: UUID? = null, val status: SessionStatus? = null,
	val search: String? = null, val grade: String? = null, val from: LocalDate? = null, val to: LocalDate? = null,
)

/** The lessons of a teacher's groups, with attendance. Another teacher's are "not found". */
@Service
@Transactional
class GroupSessionService(
	private val sessions: GroupSessionRepository,
	private val attended: SessionStudentRepository,
	private val groupRepository: TeachingGroupRepository,
	private val seasons: SeasonService,
	private val groups: TeachingGroupService,
	private val users: UserRepository,
	private val children: ChildRepository,
	private val plans: PlanService,
	private val payments: PaymentService,
) : BaseService() {

	/** Every slot of today in order of time, and any other session of today or that is still running. */
	@Transactional(readOnly = true)
	fun today(teacherId: UUID): List<TodaySessionResponse> {
		val today = Season.today()
		val started = sessions.findOnDayOrRunning(teacherId, today)
		val planned = groupRepository.findOfTeacherBetween(teacherId, today, today).flatMap { group -> group.slots.filter { it.isOn(today) }.map { group to it } }
			.filter { (group, slot) -> started.none { it.isAt(group, slot.startMinute) } }
			.map { (group, slot) -> today(group, slot.startMinute, slot.minutes, group.students.size, null) }
		return (planned + started.map { today(it.teachingGroup, it.startMinute, it.minutes, it.students.size, it.toResponse()) }).sortedBy { it.startTime }
	}

	private fun today(group: TeachingGroup, startMinute: Int, minutes: Int, students: Int, session: SessionResponse?) = TodaySessionResponse(
		GroupOption(group.requireId(), group.name), group.grade, group.place, group.center?.let { GroupCenter(it.requireId(), it.name) },
		minuteOfDay(startMinute), minutes, students, session,
	)

	/** The latest first. With [centerId], only those of groups that meet there. With [byTeacher], old seasons need a plan. */
	@Transactional(readOnly = true)
	fun list(teacherId: UUID, filter: SessionFilter, page: Int, size: Int, centerId: UUID? = null, byTeacher: Boolean = false): PageResponse<SessionResponse> {
		val withOld = !byTeacher || plans.canOpenOldSeasons(teacherId)
		val wanted = Specification<GroupSession> { session, _, sql ->
			val group = session.get<TeachingGroup>("teachingGroup")
			val season = group.get<Season>("season")
			val conditions = listOfNotNull(
				sql.equal(group.get<User>("teacher").get<UUID>("id"), teacherId),
				filter.seasonId?.let { sql.equal(season.get<UUID>("id"), it) },
				filter.groupId?.let { sql.equal(group.get<UUID>("id"), it) },
				filter.status?.let { val ended = session.get<Instant>("endedAt"); if (it == SessionStatus.RUNNING) sql.isNull(ended) else sql.isNotNull(ended) },
				filter.search?.trim()?.lowercase()?.ifEmpty { null }?.let { sql.greaterThan(sql.locate(sql.lower(group.get("name")), it), 0) },
				filter.grade?.ifBlank { null }?.let { sql.equal(group.get<String>("grade"), it) },
				filter.from?.let { sql.greaterThanOrEqualTo(session.get("sessionDate"), it) },
				filter.to?.let { sql.lessThanOrEqualTo(session.get("sessionDate"), it) },
				centerId?.let { sql.equal(group.get<Any>("center").get<UUID>("id"), it) },
				if (withOld) null else sql.or(sql.isNull(season.get<UUID>("teacherId")), sql.greaterThanOrEqualTo(season.get("endDate"), Season.today())),
			)
			sql.and(*conditions.toTypedArray())
		}
		return sessions.findAll(wanted, pageOf(page, size, null, emptyMap(), LATEST_FIRST)).map { it.toResponse() }.toResponse()
	}

	@Transactional(readOnly = true)
	fun listForAdmin(teacherId: UUID, filter: SessionFilter, page: Int, size: Int): PageResponse<SessionResponse> {
		if (!users.existsById(teacherId)) throw NotFoundException(ErrorCode.USER_NOT_FOUND)
		return list(teacherId, filter, page, size)
	}

	/** With [centerId], one of a group that meets elsewhere is "not found". With [byTeacher], one of an old season needs a plan. */
	@Transactional(readOnly = true)
	fun get(teacherId: UUID, id: UUID, centerId: UUID? = null, byTeacher: Boolean = false): SessionDetailsResponse {
		val session = find(teacherId, id)
		if (centerId != null && session.teachingGroup.center?.id != centerId) throw NotFoundException(ErrorCode.SESSION_NOT_FOUND)
		if (byTeacher) plans.requireMayOpen(session.teachingGroup.season)
		return session.toDetails()
	}

	/** Everyone in the group now is expected. A teacher has one running session at a time, and each slot is held once a day. */
	fun start(teacherId: UUID, groupId: UUID, request: StartSessionRequest): SessionDetailsResponse {
		// Locks the teacher, so two starts at once cannot both succeed.
		val group = groups.findTaught(teacherId, groupId)
		if (users.findById(teacherId).orElse(null)?.status != UserStatus.ACTIVE) throw ConflictException(ErrorCode.TEACHER_NOT_ACTIVE)
		val today = Season.today()
		val start = request.startTime.hour * 60 + request.startTime.minute
		val slot = group.slots.find { it.isOn(today) && it.startMinute == start }?.takeIf { today in group.season.startDate..group.season.endDate }
			?: throw ConflictException(ErrorCode.SESSION_NOT_TODAY)
		val started = sessions.findOnDayOrRunning(teacherId, today)
		started.find { it.endedAt == null }?.let { throw ConflictException(ErrorCode.SESSION_RUNNING, it.teachingGroup.name) }
		if (started.any { it.isAt(group, start) }) throw ConflictException(ErrorCode.SESSION_ALREADY_HELD)
		val session = GroupSession(group, today, start, slot.minutes, startedAt = now())
		val price = groups.priceOf(group)
		group.students.forEach { session.add(it, it.toResponse(price).pricePerSession) }
		return sessions.saveAndFlush(session).toDetails()
	}

	/** The same goes for the four below: they can be corrected after the session has ended, until the season ends. */
	fun takeAttendance(teacherId: UUID, id: UUID, request: AttendanceRequest) = change(teacherId, id) { session ->
		for (sent in request.students) {
			val student = session.student(sent.kind, sent.id)
			student.attendance = sent.attendance
			student.note = sent.note.orNullIfBlank()
		}
	}

	fun markQuiz(teacherId: UUID, id: UUID, request: QuizRequest) = change(teacherId, id) { session ->
		session.quizTitle = request.title.orNullIfBlank()
		for (sent in request.students) session.student(sent.kind, sent.id).mark = sent.mark
	}

	fun noteBehavior(teacherId: UUID, id: UUID, request: BehaviorRequest) = change(teacherId, id) { session ->
		for (sent in request.students) {
			val student = session.student(sent.kind, sent.id)
			student.behavior = sent.behavior
			student.behaviorNote = sent.note.orNullIfBlank()
		}
	}

	fun checkHomework(teacherId: UUID, id: UUID, request: HomeworkRequest) = change(teacherId, id) { session ->
		for (sent in request.students) {
			val student = session.student(sent.kind, sent.id)
			student.homeworkStatus = sent.status
			student.homeworkNote = sent.note.orNullIfBlank()
		}
	}

	/** From then on the parents see it, and any later correction. */
	fun sendReport(teacherId: UUID, id: UUID, request: ReportRequest) = change(teacherId, id) { session ->
		if (request.homeworkDue?.let { it < session.sessionDate } == true) throw BadRequestException(ErrorCode.INVALID_HOMEWORK_DATE)
		session.topic = request.topic.trim()
		session.homework = request.homework.orNullIfBlank()
		session.homeworkDue = request.homeworkDue
		for (sent in request.notes) session.student(sent.kind, sent.id).parentNote = sent.note.orNullIfBlank()
		if (session.reportSentAt == null) session.reportSentAt = now()
	}

	private fun change(teacherId: UUID, id: UUID, change: (GroupSession) -> Unit): SessionDetailsResponse {
		seasons.lock(teacherId)
		val session = find(teacherId, id)
		// One that is still running can always be finished.
		if (session.endedAt != null) {
			seasons.requireOpen(session.teachingGroup.season)
			plans.requireMayTeach(session.teachingGroup)
		}
		change(session)
		sessions.saveAndFlush(session)
		if (session.endedAt != null) payments.sessionChanged(session)
		return session.toDetails()
	}

	/** Someone who joined the group after the session started is added to it, but not after it has ended. */
	private fun GroupSession.student(kind: StudentKind, id: UUID): SessionStudent {
		students.find { it.isFor(kind, id) }?.let { return it }
		val seat = teachingGroup.students.find { it.isFor(kind, id) }.takeIf { endedAt == null }.orNotFound(ErrorCode.NOT_YOUR_STUDENT)
		return add(seat, seat.toResponse(groups.priceOf(teachingGroup)).pricePerSession)
	}

	private fun String?.orNullIfBlank() = this?.trim()?.ifEmpty { null }

	fun end(teacherId: UUID, id: UUID): SessionDetailsResponse {
		val session = findRunning(teacherId, id)
		if (session.students.any { it.attendance == null }) throw ConflictException(ErrorCode.ATTENDANCE_MISSING)
		session.endedAt = now()
		sessions.saveAndFlush(session)
		payments.sessionChanged(session)
		return session.toDetails()
	}

	/** For one started by mistake. Its slot can then be started again. */
	fun cancel(teacherId: UUID, id: UUID) = findRunning(teacherId, id).markDeleted()

	/** The latest first. */
	@Transactional(readOnly = true)
	fun ofStudent(kind: StudentKind, id: UUID, page: Int, size: Int, withNotes: Boolean, teacherId: UUID? = null, centerId: UUID? = null): AttendanceResponse {
		if (kind == StudentKind.USER && !users.existsById(id)) throw NotFoundException(ErrorCode.USER_NOT_FOUND)
		if (kind == StudentKind.CHILD && !children.existsById(id)) throw NotFoundException(ErrorCode.CHILD_NOT_FOUND)
		return historyOf(id, page, size, withNotes, teacherId, centerId)
	}

	/** Another user's child is "not found". */
	@Transactional(readOnly = true)
	fun ofOwnChild(userId: UUID, id: UUID, teacherId: UUID?, page: Int, size: Int): AttendanceResponse {
		if (children.findByIdAndUserId(id, userId) == null) throw NotFoundException(ErrorCode.CHILD_NOT_FOUND)
		return historyOf(id, page, size, withNotes = false, teacherId = teacherId)
	}

	/** Also for someone who is no longer a student of the teacher. */
	@Transactional(readOnly = true)
	fun ofTeachersStudent(teacherId: UUID, id: UUID, page: Int, size: Int): AttendanceResponse = historyOf(id, page, size, withNotes = true, teacherId = teacherId)

	private fun historyOf(id: UUID, page: Int, size: Int, withNotes: Boolean, teacherId: UUID? = null, centerId: UUID? = null): AttendanceResponse {
		val pageable = pageOf(page, size, null, emptyMap(), Sort.unsorted()).let { PageRequest.of(it.pageNumber, it.pageSize) }
		val totals = attended.countOfStudent(id, teacherId, centerId).associate { it.attendance to it.total }
		fun total(attendance: Attendance) = totals[attendance] ?: 0
		val found = attended.findOfStudent(id, teacherId, centerId, pageable)
		val results = attended.countResultsOfStudent(id, teacherId, centerId, sentOnly = !withNotes)
		fun total(behavior: Behavior) = results.find { it.behavior == behavior }?.total ?: 0
		val marks = results.sumOf { it.marks }
		return AttendanceResponse(
			total(Attendance.PRESENT), total(Attendance.LATE), total(Attendance.ABSENT),
			if (marks == 0L) null else (results.sumOf { it.points ?: 0 }.toDouble() / marks).oneDecimal(),
			total(Behavior.GREAT), total(Behavior.GOOD), total(Behavior.NEEDS_CARE),
			found.map {
				val session = it.session
				val group = session.teachingGroup
				val report = withNotes || session.reportSentAt != null
				StudentSessionResponse(
					session.requireId(), group.season.requireId(), group.teacher.toTeacherOption(), GroupOption(group.requireId(), group.name),
					session.sessionDate, minuteOfDay(session.startMinute), session.minutes, session.status(), it.attendance, it.note.takeIf { withNotes },
					it.mark.takeIf { report }, it.behavior.takeIf { report }, it.behaviorNote.takeIf { report }, session.topic, session.homework, session.homeworkDue,
					it.homeworkStatus.takeIf { report }, it.homeworkNote.takeIf { report }, it.parentNote.takeIf { report },
					session.reportSentAt,
				)
			}.toResponse(),
		)
	}

	/** To end or cancel it. Works also after the last day of the season, so a session never stays open. */
	private fun findRunning(teacherId: UUID, id: UUID): GroupSession {
		seasons.lock(teacherId)
		return find(teacherId, id).also { if (it.endedAt != null) throw ConflictException(ErrorCode.SESSION_ENDED) }
	}

	private fun find(teacherId: UUID, id: UUID): GroupSession = sessions.findOwn(id, teacherId).orNotFound(ErrorCode.SESSION_NOT_FOUND)

	private fun GroupSession.isAt(group: TeachingGroup, minute: Int) =
		teachingGroup.id == group.id && startMinute == minute && sessionDate == Season.today()

	/** As precise as the database. */
	private fun now(): Instant = Instant.now().truncatedTo(ChronoUnit.MICROS)

	private companion object {
		val LATEST_FIRST: Sort = Sort.by(Sort.Direction.DESC, "sessionDate", "startMinute")
	}
}
