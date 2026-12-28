package com.elmistr.backend.requests

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Size

/** Fields left out are not changed. */
data class UpdateUserRequest(
	@field:Size(min = 2, max = 150, message = "{validation.size}")
	val fullName: String?,
	@field:Email(message = "{validation.email}") @field:Size(min = 3, max = 254, message = "{validation.size}")
	val email: String?,
	val phone: String?,
)
