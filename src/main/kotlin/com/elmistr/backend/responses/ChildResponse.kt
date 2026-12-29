package com.elmistr.backend.responses

import com.elmistr.backend.entities.Child
import com.elmistr.backend.enums.SchoolType
import java.util.UUID

data class ChildResponse(
	val id: UUID,
	val firstName: String,
	val lastName: String,
	val grade: String,
	/** Null until the user fills it in, when a teacher added the child. */
	val schoolType: SchoolType?,
	val school: String?,
)

fun Child.toResponse() = ChildResponse(requireId(), firstName, lastName, grade, schoolType, school)
