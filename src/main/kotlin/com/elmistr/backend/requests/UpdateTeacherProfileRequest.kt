package com.elmistr.backend.requests

import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.Range

/** Fields left out are not changed. An empty [about] removes it. */
data class UpdateTeacherProfileRequest(
	@field:Size(max = 1000, message = "{validation.max}")
	val about: String?,
	@field:Range(min = 0, max = 70, message = "{validation.range}")
	val yearsOfExperience: Int?,
	val takingNewStudents: Boolean?,
	@field:Size(min = 1, message = "{validation.required}")
	val grades: Set<String>?,
)
