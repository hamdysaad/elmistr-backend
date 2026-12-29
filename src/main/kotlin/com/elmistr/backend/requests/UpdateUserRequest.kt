package com.elmistr.backend.requests

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/** Fields left out are not changed. */
data class UpdateUserRequest(
	@field:Size(max = 75, message = "{validation.max}") @field:Pattern(regexp = ".*\\S.*", message = "{validation.required}")
	val firstName: String?,
	@field:Size(max = 75, message = "{validation.max}") @field:Pattern(regexp = ".*\\S.*", message = "{validation.required}")
	val lastName: String?,
	@field:Email(message = "{validation.email}") @field:Size(min = 3, max = 254, message = "{validation.size}")
	val email: String?,
	val phone: String?,
)
