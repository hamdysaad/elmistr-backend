package com.elmistr.backend.requests

import com.elmistr.backend.enums.SchoolType
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/** Fields left out are not changed. An empty [school] removes it. */
data class UpdateChildRequest(
	@field:Size(max = 75, message = "{validation.max}") @field:Pattern(regexp = ".*\\S.*", message = "{validation.required}")
	val firstName: String?,
	@field:Size(max = 75, message = "{validation.max}") @field:Pattern(regexp = ".*\\S.*", message = "{validation.required}")
	val lastName: String?,
	val grade: String?,
	val schoolType: SchoolType?,
	@field:Size(max = 150, message = "{validation.max}")
	val school: String?,
)
