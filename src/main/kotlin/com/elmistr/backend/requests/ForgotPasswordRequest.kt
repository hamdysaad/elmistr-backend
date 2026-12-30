package com.elmistr.backend.requests

import com.elmistr.backend.enums.OtpChannel
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class ForgotPasswordRequest(
	/** Email or phone number of the account. The code goes to the phone number or email of the account, never to another one. */
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 254, message = "{validation.max}")
	val identifier: String,
	/** Leave it out the first time. To send a code again another way, one of `GET /api/auth/codes/channels`. */
	val channel: OtpChannel? = null,
)
