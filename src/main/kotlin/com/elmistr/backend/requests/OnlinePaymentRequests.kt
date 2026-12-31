package com.elmistr.backend.requests

import com.elmistr.backend.enums.PaymentMethod
import com.elmistr.backend.enums.PayoutKind
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class PayOnlineRequest(val way: PaymentMethod)

data class PayoutAccountRequest(
	val kind: PayoutKind,
	@field:NotBlank(message = "{validation.required}")
	@field:Size(max = 60, message = "{validation.max}")
	@field:Schema(description = "The mobile number of a wallet, or the IBAN of a bank account in Egypt")
	val number: String,
	@field:NotBlank(message = "{validation.required}")
	@field:Size(max = 160, message = "{validation.max}")
	@field:Schema(description = "As it is on the national ID of the teacher")
	val holderName: String,
)

data class WaysToPayRequest(val cash: Boolean, val online: Boolean)

data class CheckPayoutAccountRequest(
	val approved: Boolean,
	@field:Pattern(regexp = "[0-9]{1,18}", message = "{validation.invalid}")
	@field:Schema(description = "The number that the payment company gave to this teacher (`mid` at Paymob), to which it sends the money. Needed when `approved` is true")
	val merchantId: String?,
	@field:Size(max = 500, message = "{validation.max}")
	@field:Schema(description = "For the teacher. Needed when `approved` is false")
	val reason: String?,
)
