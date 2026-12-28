package com.elmistr.backend.requests

import com.elmistr.backend.enums.SocialProvider
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class LinkSocialAccountRequest(
	val provider: SocialProvider,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 8192, message = "{validation.max}")
	val token: String,
)
