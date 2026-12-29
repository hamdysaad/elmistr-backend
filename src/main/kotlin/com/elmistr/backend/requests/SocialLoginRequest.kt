package com.elmistr.backend.requests

import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.SocialProvider
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/**
 * [token] is the ID token for Google and Apple, or the access token for Facebook.
 * [role] is only needed the first time, and the names only if the provider does not give one (Apple).
 */
data class SocialLoginRequest(
	val provider: SocialProvider,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 8192, message = "{validation.max}")
	val token: String,
	val role: RoleName?,
	@field:Size(max = 75, message = "{validation.max}")
	val firstName: String?,
	@field:Size(max = 75, message = "{validation.max}")
	val lastName: String?,
	/** Shown in the list of signed-in devices, such as "Samsung A54". */
	@field:Size(max = 100, message = "{validation.max}")
	val deviceName: String? = null,
)
