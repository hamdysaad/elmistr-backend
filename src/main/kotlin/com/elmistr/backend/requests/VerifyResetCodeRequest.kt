package com.elmistr.backend.requests

import com.elmistr.backend.enums.App
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class VerifyResetCodeRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 254, message = "{validation.max}")
	val identifier: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 20, message = "{validation.max}")
	val code: String,
	/** The same as when the code was asked for. */
	val role: App? = null,
)
