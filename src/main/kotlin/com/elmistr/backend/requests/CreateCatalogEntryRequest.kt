package com.elmistr.backend.requests

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.Range

data class CreateCatalogEntryRequest(
	/** Such as `PRIMARY_3` or `MATH`. It cannot be changed later. */
	@field:Pattern(regexp = "[A-Z][A-Z0-9_]{0,19}", message = "{validation.code}")
	val code: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 50, message = "{validation.max}")
	val nameEn: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 50, message = "{validation.max}")
	val nameAr: String,
	/** Lower numbers come first. */
	@field:Range(min = 0, max = 10_000, message = "{validation.range}")
	val sortOrder: Int,
)
