package com.elmistr.backend.responses

import com.elmistr.backend.entities.Center
import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.GroupStudent
import com.elmistr.backend.entities.TeacherPrice
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.Season
import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.SeasonStatus
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import com.fasterxml.jackson.annotation.JsonFormat
import io.swagger.v3.oas.annotations.media.Schema
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/** The apps name a season after its dates. */
data class SeasonResponse(
	val id: UUID,
	/** Whose season it is. Null when it belongs to a teacher. */
	val center: GroupCenter?,
	val startDate: LocalDate,
	val endDate: LocalDate,
	val status: SeasonStatus,
	val groupCount: Int,
	val studentCount: Int,
)

data class SeasonDetailsResponse(
	val season: SeasonResponse,
	val groups: List<GroupResponse>,
	/** Of all these groups together. */
	val progress: ProgressResponse,
	/** Of each group, in the same order as `groups`. */
	val groupProgress: List<GroupProgressResponse>,
)

/** Counts the sessions that have ended. */
data class ProgressResponse(
	val sessionCount: Long,
	/** Of everyone who was expected, how many came, also late. Null while nobody was. */
	val attendancePercent: Int?,
)

data class GroupProgressResponse(val groupId: UUID, val progress: ProgressResponse)

data class GroupResponse(
	val id: UUID,
	val seasonId: UUID,
	/** Who teaches it. */
	val teacher: GroupTeacher,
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

data class GroupTeacher(val id: UUID, val fullName: String)

data class GroupCenter(val id: UUID, val name: String)

/** `date` is null when it repeats every week. */
data class SlotResponse(
	val id: UUID,
	val day: DayOfWeek,
	val date: LocalDate?,
	@field:JsonFormat(pattern = "HH:mm") @field:Schema(type = "string", example = "17:00")
	val startTime: LocalTime,
	val minutes: Int,
)

data class GroupDetailsResponse(
	val group: GroupResponse,
	val students: List<GroupStudentResponse>,
	val progress: ProgressResponse,
	/** Of each student, in the same order as `students`. */
	val studentProgress: List<StudentProgressResponse>,
)

/** In the season, also in a group they were moved from. Counts the sessions that have ended. */
data class StudentProgressResponse(
	val kind: StudentKind,
	val id: UUID,
	/** How many they came to, also late. */
	val attendedCount: Long,
	/** How many they were expected in. */
	val sessionCount: Long,
	/** Out of 10, with one decimal. Null without marks. */
	val quizAverage: Double?,
)

data class GroupStudentResponse(
	val kind: StudentKind,
	/** Of the user or of the child, depending on [kind]. */
	val id: UUID,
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
data class SeasonStudentResponse(
	val kind: StudentKind,
	val id: UUID,
	val fullName: String,
	/** Null for a user who has not said what they study. */
	val grade: String?,
	/** Null when they are in no group of this season. */
	val group: GroupOption?,
)

/** A group that a student is in, with its teacher and season. */
data class StudyGroupResponse(
	val teacher: TeacherOption,
	val season: SeasonOption,
	val group: GroupResponse,
	val paysFor: BookingLength,
	val paidInCash: Boolean,
	/** EGP for one session. Null until the teacher sets prices for this grade and place. */
	val pricePerSession: Int?,
)

data class SeasonOption(val id: UUID, val startDate: LocalDate, val endDate: LocalDate, val status: SeasonStatus)

data class GroupOption(val id: UUID, val name: String)

fun Season.toOption() = SeasonOption(requireId(), startDate, endDate, status())

fun Center.toGroupCenter() = GroupCenter(requireId(), name)

/** Counts only these [groups]. */
fun Season.toResponse(groups: Collection<TeachingGroup> = this.groups) =
	SeasonResponse(requireId(), center?.toGroupCenter(), startDate, endDate, status(), groups.size, groups.sumOf { it.students.size })

/** Saturday is the first day of the week. */
val SLOT_ORDER: Comparator<GroupSlot> = compareBy({ it.weekday.plus(2).value }, { it.startMinute }, { it.onlyOn })

fun TeachingGroup.toResponse(price: TeacherPrice?) = GroupResponse(
	requireId(), season.requireId(), GroupTeacher(teacher.requireId(), teacher.fullName), name, grade, place, center?.toGroupCenter(), seats, students.size,
	slots.sortedWith(SLOT_ORDER).map { it.toResponse() },
	price?.toResponse(),
)

/** A slot of a teacher's own season. `date` is null when it repeats every week. */
data class SeasonSlotResponse(
	val id: UUID,
	val day: DayOfWeek,
	val date: LocalDate?,
	@field:JsonFormat(pattern = "HH:mm") @field:Schema(type = "string", example = "17:00")
	val startTime: LocalTime,
	val minutes: Int,
	/** Which group meets then. Null while the slot is free. */
	val group: GroupOption?,
)

fun GroupSlot.toResponse() = SlotResponse(requireId(), weekday, onlyOn, LocalTime.of(startMinute / 60, startMinute % 60), minutes)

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
