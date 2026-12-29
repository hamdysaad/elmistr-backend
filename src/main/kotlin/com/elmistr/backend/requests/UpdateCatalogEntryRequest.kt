package com.elmistr.backend.requests

import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.Range

/** Fields left out are not changed. */
data class UpdateCatalogEntryRequest(
	@field:Size(max = 50, message = "{validation.max}") @field:Pattern(regexp = ".*\\S.*", message = "{validation.required}")
	val nameEn: String?,
	@field:Size(max = 50, message = "{validation.max}") @field:Pattern(regexp = ".*\\S.*", message = "{validation.required}")
	val nameAr: String?,
	@field:Range(min = 0, max = 10_000, message = "{validation.range}")
	val sortOrder: Int?,
	/** `false` stops new use without changing anyone who has it. */
	val active: Boolean?,
)
