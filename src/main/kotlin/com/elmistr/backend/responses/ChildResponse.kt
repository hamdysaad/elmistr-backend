package com.elmistr.backend.responses

import com.elmistr.backend.entities.Child
import com.elmistr.backend.enums.SchoolType

data class ChildResponse(
	val id: Long,
	val firstName: String,
	val lastName: String,
	val grade: String,
	val schoolType: SchoolType,
	val school: String?,
)

fun Child.toResponse() = ChildResponse(requireId(), firstName, lastName, grade, schoolType, school)
