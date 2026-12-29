package com.elmistr.backend.requests

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class LoginRequest(
	/** Email or phone number. */
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 254, message = "{validation.max}")
	val identifier: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 200, message = "{validation.max}")
	val password: String,
	/** Shown in the list of signed-in devices, such as "Samsung A54". */
	@field:Size(max = 100, message = "{validation.max}")
	val deviceName: String? = null,
)
