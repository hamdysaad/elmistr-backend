package com.elmistr.backend.responses

import com.elmistr.backend.entities.Student
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.StudentKind
import java.util.UUID

/** The teachers and centers a user or child learns with. */
data class MembershipsResponse(val teachers: List<TeacherOption>, val centers: List<CenterOption>)

/** A teacher as users see them, so without a phone number or email. */
data class TeacherOption(val id: UUID, val fullName: String, val subjects: List<String>)

/** Someone who learns with a teacher or at a center. */
data class StudentResponse(
	val kind: StudentKind,
	/** Of the user or of the child, depending on [kind]. */
	val id: UUID,
	val fullName: String,
	/** Null for a user who has not said what they study. */
	val grade: String?,
	/**
	 * The user who manages this child. Null for a user, and until an invited parent signs up. Centers see it only for
	 * their own students, and a teacher who added the child only once the parent has filled it in: anyone can add a child
	 * to a phone number, and must not learn whose it is.
	 */
	val managedBy: String?,
)

fun User.toTeacherOption() = TeacherOption(requireId(), fullName, subjects.sorted())

fun Student.toMemberships() = MembershipsResponse(
	teachers.sortedBy { it.fullName }.map { it.toTeacherOption() },
	studyCenters.sortedBy { it.name }.map { it.toOption() },
)
