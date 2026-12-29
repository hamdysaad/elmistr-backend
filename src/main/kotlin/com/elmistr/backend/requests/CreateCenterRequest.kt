package com.elmistr.backend.requests

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import jakarta.validation.constraints.NotNull
import org.hibernate.validator.constraints.Range

data class CreateCenterRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 150, message = "{validation.max}")
	val name: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 300, message = "{validation.max}")
	val address: String,
	@field:NotNull(message = "{validation.required}") @field:Range(min = -90, max = 90, message = "{validation.range}")
	val lat: Double?,
	@field:NotNull(message = "{validation.required}") @field:Range(min = -180, max = 180, message = "{validation.range}")
	val lng: Double?,
)
