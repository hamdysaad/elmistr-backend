package com.elmistr.backend.requests

import com.elmistr.backend.enums.App
import com.elmistr.backend.enums.OtpChannel
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class SendCodeRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 30, message = "{validation.max}")
	val phone: String,
	val purpose: Purpose,
	/** Leave it out the first time. To send a code again another way, one of `GET /api/auth/codes/channels`. */
	val channel: OtpChannel? = null,
	/**
	 * Only for `LOGIN`. Which app asks: `TEACHER` for the teacher app, `USER` for the parent app. Always send it, because the same phone
	 * number or email can have an account in each. Without it, the account of the teacher comes first.
	 */
	val role: App? = null,
) {
	enum class Purpose { SIGN_UP, LOGIN }
}
