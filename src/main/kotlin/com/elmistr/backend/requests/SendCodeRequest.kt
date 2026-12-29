package com.elmistr.backend.requests

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class SendCodeRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 30, message = "{validation.max}")
	val phone: String,
	val purpose: Purpose,
) {
	enum class Purpose { SIGN_UP, LOGIN }
}
