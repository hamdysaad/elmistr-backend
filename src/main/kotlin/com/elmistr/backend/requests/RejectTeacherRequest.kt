package com.elmistr.backend.requests

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class RejectTeacherRequest(
	/** The teacher sees this text. */
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 500, message = "{validation.max}")
	val reason: String,
)
