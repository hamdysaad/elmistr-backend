package com.elmistr.backend.responses

import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.GroupStudent
import com.elmistr.backend.entities.TeacherPrice
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.TeachingSession
import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.SessionStatus
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import com.fasterxml.jackson.annotation.JsonFormat
import io.swagger.v3.oas.annotations.media.Schema
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** The apps name a session after its dates. */
data class SessionResponse(
	val id: Long,
	val startDate: LocalDate,
	val endDate: LocalDate,
	val status: SessionStatus,
	val groupCount: Int,
	val studentCount: Int,
)

data class SessionDetailsResponse(val session: SessionResponse, val groups: List<GroupResponse>)

data class GroupResponse(
	val id: Long,
	val sessionId: Long,
	val name: String,
	val grade: String,
	val place: TeachingPlace,
	/** Only for `CENTER`. */
	val center: GroupCenter?,
	val seats: Int,
	val studentCount: Int,
	/** From Saturday to Friday. */
	val slots: List<SlotResponse>,
	/** The teacher's prices for this grade and place. Null until they set them. */
	val price: PriceResponse?,
)

data class GroupCenter(val id: Long, val name: String)

/** `date` is null when it repeats every week. */
data class SlotResponse(
	val day: DayOfWeek,
	val date: LocalDate?,
	@field:JsonFormat(pattern = "HH:mm") @field:Schema(type = "string", example = "17:00")
	val startTime: LocalTime,
	val minutes: Int,
)

data class GroupDetailsResponse(val group: GroupResponse, val students: List<GroupStudentResponse>)

data class GroupStudentResponse(
	val kind: StudentKind,
	/** Of the user or of the child, depending on [kind]. */
	val id: Long,
	val fullName: String,
	val grade: String?,
	val paysFor: BookingLength,
	val paidInCash: Boolean,
	/** EGP for one session. Null until the teacher sets prices for this grade and place. */
	val pricePerSession: Int?,
)

data class NewStudentResponse(
	val student: GroupStudentResponse,
	/** False when WhatsApp invitations are not set up on the server. */
	val invitationSent: Boolean,
	val group: GroupResponse,
)

/** One of the teacher's students, and the group they are in. */
data class SessionStudentResponse(
	val kind: StudentKind,
	val id: Long,
	val fullName: String,
	/** Null for a user who has not said what they study. */
	val grade: String?,
	/** The user who manages this child. Null for a user, and until an invited parent signs up. */
	val managedBy: String?,
	/** Null when they are in no group of this session. */
	val group: GroupOption?,
)

/** A group that a student is in, with its teacher and session. */
data class StudyGroupResponse(
	val teacher: TeacherOption,
	val session: SessionOption,
	val group: GroupResponse,
	val paysFor: BookingLength,
	val paidInCash: Boolean,
	/** EGP for one session. Null until the teacher sets prices for this grade and place. */
	val pricePerSession: Int?,
)

data class SessionOption(val id: Long, val startDate: LocalDate, val endDate: LocalDate, val status: SessionStatus)

data class GroupOption(val id: Long, val name: String)

/** Counts only these [groups]. */
fun TeachingSession.toResponse(groups: Collection<TeachingGroup> = this.groups) =
	SessionResponse(requireId(), startDate, endDate, status(), groups.size, groups.sumOf { it.students.size })

fun TeachingGroup.toResponse(price: TeacherPrice?) = GroupResponse(
	requireId(), session.requireId(), name, grade, place, center?.let { GroupCenter(it.requireId(), it.name) }, seats, students.size,
	// Saturday is the first day of the week.
	slots.sortedWith(compareBy({ it.weekday.plus(2).value }, { it.startMinute }, { it.onlyOn })).map { it.toResponse() },
	price?.toResponse(),
)

fun GroupSlot.toResponse() = SlotResponse(weekday, onlyOn, LocalTime.of(startMinute / 60, startMinute % 60), minutes)

fun GroupStudent.toResponse(price: TeacherPrice?) = GroupStudentResponse(
	kind, studentId, fullName, studentGrade, paysFor, paidInCash,
	price?.let {
		when (paysFor) {
			BookingLength.ONE_SESSION -> it.oneSession
			BookingLength.SEVERAL_SESSIONS -> it.severalSessions
			BookingLength.TERM -> it.term
			BookingLength.FULL_YEAR -> it.fullYear
		}
	},
)
