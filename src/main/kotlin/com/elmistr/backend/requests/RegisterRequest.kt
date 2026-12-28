package com.elmistr.backend.requests

import com.elmistr.backend.common.ValidPassword
import com.elmistr.backend.enums.RoleName
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Size

/** Needs an email, a phone number, or both. */
data class RegisterRequest(
	@field:Size(min = 2, max = 150, message = "{validation.size}")
	val fullName: String,
	@field:Email(message = "{validation.email}") @field:Size(min = 3, max = 254, message = "{validation.size}")
	val email: String?,
	val phone: String?,
	@field:ValidPassword
	val password: String,
	val role: RoleName,
)
