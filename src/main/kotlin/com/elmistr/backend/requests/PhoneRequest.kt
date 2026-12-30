package com.elmistr.backend.requests

import com.elmistr.backend.enums.OtpChannel
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class PhoneRequest(
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 30, message = "{validation.max}")
	val phone: String,
	/** Leave it out the first time. To send a code again another way, one of `GET /api/auth/codes/channels`. */
	val channel: OtpChannel? = null,
)
