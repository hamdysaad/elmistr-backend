package com.elmistr.backend.requests

import com.elmistr.backend.enums.App
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CodeLoginRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 30, message = "{validation.max}")
	val phone: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 20, message = "{validation.max}")
	val code: String,
	@field:Size(max = 100, message = "{validation.max}")
	val deviceName: String?,
	/**
	 * Which app asks: `TEACHER` for the teacher app, `USER` for the parent app. Always send it, because the same phone
	 * number or email can have an account in each. Without it, the account of the teacher comes first.
	 */
	val role: App? = null,
)
