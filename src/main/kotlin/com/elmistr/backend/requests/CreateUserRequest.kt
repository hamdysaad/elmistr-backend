package com.elmistr.backend.requests

import com.elmistr.backend.common.ValidPassword
import com.elmistr.backend.enums.RoleName
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

data class CreateUserRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 75, message = "{validation.max}")
	val firstName: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 75, message = "{validation.max}")
	val lastName: String,
	@field:Email(message = "{validation.email}") @field:Size(min = 3, max = 254, message = "{validation.size}")
	val email: String?,
	val phone: String?,
	@field:ValidPassword
	val password: String,
	@field:NotEmpty(message = "{validation.required}")
	val roles: Set<RoleName>,
)
