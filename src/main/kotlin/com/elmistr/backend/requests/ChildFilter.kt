package com.elmistr.backend.requests

import jakarta.validation.constraints.Size

data class ChildFilter(
	/** Part of the name. */
	@field:Size(max = 100, message = "{validation.max}")
	val search: String?,
	val grade: String?,
)
