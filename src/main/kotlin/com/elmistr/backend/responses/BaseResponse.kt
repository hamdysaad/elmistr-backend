package com.elmistr.backend.responses

import com.elmistr.backend.exceptions.ErrorCode
import io.swagger.v3.oas.annotations.media.Schema

/** What every endpoint answers with, except those that send a file. All fields are always there. */
data class BaseResponse<out T>(
	@field:Schema(description = "False for every error")
	val success: Boolean,
	@field:Schema(description = "Which error it is, the same in every language. Null when it worked.")
	val code: ErrorCode? = null,
	@field:Schema(description = "Text to show the user, in the language of the Accept-Language header. Always there for an error.")
	val message: String? = null,
	@field:Schema(description = "What was asked for. Null for an error, and when there is nothing to send.")
	val data: T? = null,
	@field:Schema(description = "Problem with each invalid field, by field name. Empty for other errors.")
	val errors: Map<String, String> = emptyMap(),
)
