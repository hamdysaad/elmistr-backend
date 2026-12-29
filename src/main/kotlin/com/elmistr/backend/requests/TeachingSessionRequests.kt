package com.elmistr.backend.requests

import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.Range
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

data class CreateSessionRequest(val startDate: LocalDate, val endDate: LocalDate)

/** Fields left out are not changed. */
data class UpdateSessionRequest(val startDate: LocalDate?, val endDate: LocalDate?)

data class CreateGroupRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 100, message = "{validation.max}")
	val name: String,
	val grade: String,
	val place: TeachingPlace,
	/** Only for `CENTER`: one of the teacher's centers. Can be left out by a teacher who has only one. */
	val centerId: UUID?,
	/** 1 for a private student. */
	@field:Range(min = 1, max = 500, message = "{validation.range}")
	val seats: Int,
	@field:Valid @field:Size(min = 1, max = 50, message = "{validation.invalid}")
	val slots: List<SlotRequest>,
)

/** Fields left out are not changed. When `slots` is sent, it replaces all of them. */
data class UpdateGroupRequest(
	@field:Size(max = 100, message = "{validation.max}") @field:Pattern(regexp = ".*\\S.*", message = "{validation.required}")
	val name: String?,
	val grade: String?,
	val place: TeachingPlace?,
	val centerId: UUID?,
	@field:Range(min = 1, max = 500, message = "{validation.range}")
	val seats: Int?,
	@field:Valid @field:Size(min = 1, max = 50, message = "{validation.invalid}")
	val slots: List<SlotRequest>?,
)

/** Either `day`, for every week, or `date`, for a single lesson. */
data class SlotRequest(
	val day: DayOfWeek?,
	val date: LocalDate?,
	/** In Egypt, to the minute. */
	@field:Schema(type = "string", example = "17:00")
	val startTime: LocalTime,
	@field:Range(min = 15, max = 480, message = "{validation.range}")
	val minutes: Int,
)

/** Everyone in the group: a student left out is removed from it. */
data class GroupStudentsRequest(
	@field:Size(max = 500, message = "{validation.invalid}")
	val students: List<StudentReference>,
)

data class StudentReference(val kind: StudentKind, val id: UUID)

/** For a student who joined the teacher outside the app. */
data class NewStudentRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 75, message = "{validation.max}")
	val firstName: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 75, message = "{validation.max}")
	val lastName: String,
	val parentPhone: String,
	val paysFor: BookingLength,
	/** False when left out. */
	val paidInCash: Boolean?,
)

/** Fields left out are not changed. */
data class UpdateGroupStudentRequest(val paysFor: BookingLength?, val paidInCash: Boolean?)
