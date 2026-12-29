package com.elmistr.backend.requests

import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.Range

/** Fields left out are not changed. */
data class UpdateCenterRequest(
	@field:Size(max = 150, message = "{validation.max}") @field:Pattern(regexp = ".*\\S.*", message = "{validation.required}")
	val name: String?,
	@field:Size(max = 300, message = "{validation.max}") @field:Pattern(regexp = ".*\\S.*", message = "{validation.required}")
	val address: String?,
	@field:Range(min = -90, max = 90, message = "{validation.range}")
	val lat: Double?,
	@field:Range(min = -180, max = 180, message = "{validation.range}")
	val lng: Double?,
)
