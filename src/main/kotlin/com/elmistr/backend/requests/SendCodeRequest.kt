package com.elmistr.backend.requests

import com.elmistr.backend.enums.OtpChannel
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class SendCodeRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 30, message = "{validation.max}")
	val phone: String,
	val purpose: Purpose,
	/** Leave it out the first time. To send a code again another way, one of `GET /api/auth/codes/channels`. */
	val channel: OtpChannel? = null,
) {
	enum class Purpose { SIGN_UP, LOGIN }
}
