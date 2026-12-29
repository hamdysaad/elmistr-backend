package com.elmistr.backend.requests

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class PhoneRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 30, message = "{validation.max}")
	val phone: String,
)
