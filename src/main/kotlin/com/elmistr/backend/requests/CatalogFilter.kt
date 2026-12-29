package com.elmistr.backend.requests

import jakarta.validation.constraints.Size

data class CatalogFilter(
	/** Part of the code or a name. */
	@field:Size(max = 100, message = "{validation.max}")
	val search: String?,
	val active: Boolean?,
)
