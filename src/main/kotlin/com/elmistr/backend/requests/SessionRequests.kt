package com.elmistr.backend.requests

import com.elmistr.backend.enums.Attendance
import com.elmistr.backend.enums.Behavior
import com.elmistr.backend.enums.HomeworkStatus
import com.elmistr.backend.enums.StudentKind
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import org.hibernate.validator.constraints.Range

data class StartSessionRequest(
	/** Of one of the group's slots of today, in Egypt. */
	@field:Schema(type = "string", example = "17:00")
	val startTime: LocalTime,
)

/** Students left out are not changed. */
data class AttendanceRequest(
	@field:Valid @field:Size(min = 1, max = 500, message = "{validation.invalid}")
	val students: List<StudentAttendanceRequest>,
)

data class StudentAttendanceRequest(
	val kind: StudentKind,
	val id: UUID,
	val attendance: Attendance,
	/** Only for the teacher, admins and the center. Leaving it out removes it. */
	@field:Size(max = 500, message = "{validation.max}")
	val note: String? = null,
)

/** Students left out are not changed. */
data class QuizRequest(
	/** Leaving it out removes it. */
	@field:Size(max = 100, message = "{validation.max}")
	val title: String? = null,
	@field:Valid @field:Size(min = 1, max = 500, message = "{validation.invalid}")
	val students: List<StudentMarkRequest>,
)

data class StudentMarkRequest(
	val kind: StudentKind,
	val id: UUID,
	/** Out of 10. Null removes it, such as for someone who was absent. */
	@field:Range(min = 0, max = 10, message = "{validation.range}")
	val mark: Int?,
)

/** Students left out are not changed. */
data class BehaviorRequest(
	@field:Valid @field:Size(min = 1, max = 500, message = "{validation.invalid}")
	val students: List<StudentBehaviorRequest>,
)

/** A null [behavior] removes it. */
data class StudentBehaviorRequest(
	val kind: StudentKind,
	val id: UUID,
	val behavior: Behavior?,
	/** The parent sees it with the report. Leaving it out removes it. */
	@field:Size(max = 500, message = "{validation.max}")
	val note: String? = null,
)

/** Students left out are not changed. */
data class HomeworkRequest(
	@field:Valid @field:Size(min = 1, max = 500, message = "{validation.invalid}")
	val students: List<StudentHomeworkRequest>,
)

data class StudentHomeworkRequest(
	val kind: StudentKind,
	val id: UUID,
	/** Of the homework they had for this session. Null removes it. */
	val status: HomeworkStatus?,
	/** The parent sees it with the report. Leaving it out removes it. */
	@field:Size(max = 500, message = "{validation.max}")
	val note: String? = null,
)

/** Replaces the topic and homework. */
data class ReportRequest(
	/** What the lesson covered. */
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 200, message = "{validation.max}")
	val topic: String,
	@field:Size(max = 500, message = "{validation.max}")
	val homework: String? = null,
	/** Not before the day of the session. */
	val homeworkDue: LocalDate? = null,
	/** Students left out are not changed. */
	@field:Valid @field:Size(max = 500, message = "{validation.invalid}")
	val notes: List<ParentNoteRequest> = emptyList(),
)

data class ParentNoteRequest(
	val kind: StudentKind,
	val id: UUID,
	/** Only the parent of this student sees it. Null removes it. */
	@field:Size(max = 500, message = "{validation.max}")
	val note: String?,
)
