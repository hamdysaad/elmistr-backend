package com.elmistr.backend.requests

import com.elmistr.backend.common.ValidPassword
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class ResetPasswordRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 200, message = "{validation.max}")
	val resetToken: String,
	@field:ValidPassword
	val newPassword: String,
)
