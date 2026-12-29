package com.elmistr.backend.requests

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class AddOwnStudentRequest(
	/** The email or phone number of the user, also when the student is their child. */
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 254, message = "{validation.max}")
	val identifier: String,
	/** The first or full name of the student. */
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 151, message = "{validation.max}")
	val name: String,
)
