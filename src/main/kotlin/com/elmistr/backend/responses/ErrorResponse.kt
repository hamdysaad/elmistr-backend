package com.elmistr.backend.responses

import com.elmistr.backend.exceptions.ErrorCode
import io.swagger.v3.oas.annotations.media.Schema

data class ErrorResponse(
	@field:Schema(description = "HTTP status", example = "400")
	val status: Int,
	@field:Schema(description = "Stable code, the same in every language")
	val code: ErrorCode,
	@field:Schema(description = "Text to show the user, in the language of the Accept-Language header")
	val message: String,
	@field:Schema(description = "Problem with each invalid field, by field name. Empty for other errors.")
	val errors: Map<String, String> = emptyMap(),
)
