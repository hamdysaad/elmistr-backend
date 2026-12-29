package com.elmistr.backend.requests

import com.elmistr.backend.enums.SchoolType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CreateChildRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 75, message = "{validation.max}")
	val firstName: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 75, message = "{validation.max}")
	val lastName: String,
	val grade: String,
	val schoolType: SchoolType,
	@field:Size(max = 150, message = "{validation.max}")
	val school: String?,
)
