package com.elmistr.backend.responses

import com.elmistr.backend.entities.GroupSession
import com.elmistr.backend.entities.SessionStudent
import com.elmistr.backend.enums.Attendance
import com.elmistr.backend.enums.Behavior
import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.HomeworkStatus
import com.elmistr.backend.enums.SessionStatus
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import com.fasterxml.jackson.annotation.JsonFormat
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlin.math.roundToInt

/** One lesson of a group. */
data class SessionResponse(
	val id: UUID,
	val seasonId: UUID,
	val group: GroupOption,
	val grade: String,
	val place: TeachingPlace,
	/** Only for `CENTER`. */
	val center: GroupCenter?,
	val date: LocalDate,
	@field:JsonFormat(pattern = "HH:mm") @field:Schema(type = "string", example = "17:00", description = "When it was planned, in Egypt")
	val startTime: LocalTime,
	val minutes: Int,
	val status: SessionStatus,
	val startedAt: Instant,
	val endedAt: Instant?,
	val studentCount: Int,
	val presentCount: Int,
	val lateCount: Int,
	val absentCount: Int,
	val quizTitle: String?,
	@field:Schema(description = "Out of 10, with one decimal. Null without marks")
	val quizAverage: Double?,
	val greatCount: Int,
	val goodCount: Int,
	val needsCareCount: Int,
	@field:Schema(description = "What the lesson covered. Null until the report is written")
	val topic: String?,
	val homework: String?,
	val homeworkDue: LocalDate?,
	@field:Schema(description = "When the parents first got the report. Null until then")
	val reportSentAt: Instant?,
)

data class SessionDetailsResponse(val session: SessionResponse, val students: List<SessionStudentResponse>)

/** With the name, and how they paid, on the day of the session. */
data class SessionStudentResponse(
	val kind: StudentKind,
	/** Of the user or of the child, depending on [kind]. */
	val id: UUID,
	val fullName: String,
	@field:Schema(description = "Null until the teacher takes attendance")
	val attendance: Attendance?,
	val note: String?,
	@field:Schema(description = "Of the quiz, 0 to 10")
	val mark: Int?,
	val behavior: Behavior?,
	val behaviorNote: String?,
	@field:Schema(description = "Of the homework they had for this session")
	val homeworkStatus: HomeworkStatus?,
	val homeworkNote: String?,
	@field:Schema(description = "The note to the parent in the report")
	val parentNote: String?,
	val paysFor: BookingLength,
	/** EGP. Null when the teacher had no price for this grade and place. */
	val pricePerSession: Int?,
)

/** A slot of today, and its session once it was started. */
data class TodaySessionResponse(
	val group: GroupOption,
	val grade: String,
	val place: TeachingPlace,
	/** Only for `CENTER`. */
	val center: GroupCenter?,
	@field:JsonFormat(pattern = "HH:mm") @field:Schema(type = "string", example = "17:00")
	val startTime: LocalTime,
	val minutes: Int,
	val studentCount: Int,
	@field:Schema(description = "Null until the teacher starts it")
	val session: SessionResponse?,
)

/** A student's sessions, and how many of all of them they came to. */
data class AttendanceResponse(
	val presentCount: Long,
	val lateCount: Long,
	val absentCount: Long,
	@field:Schema(description = "Out of 10, with one decimal. Null without marks")
	val quizAverage: Double?,
	val greatCount: Long,
	val goodCount: Long,
	val needsCareCount: Long,
	val sessions: PageResponse<StudentSessionResponse>,
)

data class StudentSessionResponse(
	val id: UUID,
	val seasonId: UUID,
	val teacher: TeacherOption,
	val group: GroupOption,
	val date: LocalDate,
	@field:JsonFormat(pattern = "HH:mm") @field:Schema(type = "string", example = "17:00")
	val startTime: LocalTime,
	val minutes: Int,
	val status: SessionStatus,
	@field:Schema(description = "Null until the teacher takes attendance")
	val attendance: Attendance?,
	@field:Schema(description = "Always null for students and parents, who do not see it")
	val note: String?,
	@field:Schema(description = "For students and parents, this and the fields below are null until the report is sent. 0 to 10")
	val mark: Int?,
	val behavior: Behavior?,
	val behaviorNote: String?,
	val topic: String?,
	val homework: String?,
	val homeworkDue: LocalDate?,
	@field:Schema(description = "Of the homework they had for this session")
	val homeworkStatus: HomeworkStatus?,
	val homeworkNote: String?,
	@field:Schema(description = "The teacher's note about this student")
	val parentNote: String?,
	val reportSentAt: Instant?,
)

fun Double.oneDecimal(): Double = (this * 10).roundToInt() / 10.0

fun minuteOfDay(minute: Int): LocalTime = LocalTime.of(minute / 60, minute % 60)

fun GroupSession.toResponse(): SessionResponse {
	val group = teachingGroup
	fun count(attendance: Attendance) = students.count { it.attendance == attendance }
	fun count(behavior: Behavior) = students.count { it.behavior == behavior }
	return SessionResponse(
		requireId(), group.season.requireId(), GroupOption(group.requireId(), group.name), group.grade, group.place,
		group.center?.let { GroupCenter(it.requireId(), it.name) }, sessionDate, minuteOfDay(startMinute), minutes, status(), startedAt, endedAt,
		students.size, count(Attendance.PRESENT), count(Attendance.LATE), count(Attendance.ABSENT),
		quizTitle, students.mapNotNull { it.mark }.ifEmpty { null }?.average()?.oneDecimal(),
		count(Behavior.GREAT), count(Behavior.GOOD), count(Behavior.NEEDS_CARE), topic, homework, homeworkDue, reportSentAt,
	)
}

fun GroupSession.toDetails() = SessionDetailsResponse(toResponse(), students.sortedBy { it.fullName }.map { it.toResponse() })

fun SessionStudent.toResponse() = SessionStudentResponse(kind, studentId, fullName, attendance, note, mark, behavior, behaviorNote, homeworkStatus, homeworkNote, parentNote, paysFor, pricePerSession)
