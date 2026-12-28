package com.elmistr.backend.requests

import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.SocialProvider
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/**
 * [token] is the ID token for Google and Apple, or the access token for Facebook.
 * [role] is only needed the first time, and [fullName] only if the provider does not give one (Apple).
 */
data class SocialLoginRequest(
	val provider: SocialProvider,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 8192, message = "{validation.max}")
	val token: String,
	val role: RoleName?,
	@field:Size(min = 2, max = 150, message = "{validation.size}")
	val fullName: String?,
)
