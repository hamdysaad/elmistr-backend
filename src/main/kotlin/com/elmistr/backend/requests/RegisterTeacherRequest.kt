package com.elmistr.backend.requests

import com.elmistr.backend.common.ValidPassword
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

data class RegisterTeacherRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 75, message = "{validation.max}")
	val firstName: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 75, message = "{validation.max}")
	val lastName: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 30, message = "{validation.max}")
	val phone: String,
	/** Sent to the phone, after `POST /api/auth/codes` with purpose `SIGN_UP`. */
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 20, message = "{validation.max}")
	val code: String,
	@field:NotEmpty(message = "{validation.required}")
	val subjects: Set<String>,
	@field:ValidPassword
	val password: String,
	@field:AssertTrue(message = "{validation.terms}")
	val acceptTerms: Boolean,
	@field:Size(max = 100, message = "{validation.max}")
	val deviceName: String?,
)
