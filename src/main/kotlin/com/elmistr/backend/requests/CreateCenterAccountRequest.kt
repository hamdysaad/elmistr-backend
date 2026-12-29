package com.elmistr.backend.requests

import com.elmistr.backend.common.ValidPassword
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CreateCenterAccountRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 75, message = "{validation.max}")
	val firstName: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 75, message = "{validation.max}")
	val lastName: String,
	@field:Email(message = "{validation.email}") @field:Size(min = 3, max = 254, message = "{validation.size}")
	val email: String?,
	val phone: String?,
	@field:ValidPassword
	val password: String,
)
