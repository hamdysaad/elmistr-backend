package com.elmistr.backend.requests

import jakarta.validation.constraints.Size

data class CenterFilter(
	/** Part of the name or address. */
	@field:Size(max = 100, message = "{validation.max}")
	val search: String?,
	val active: Boolean?,
)
