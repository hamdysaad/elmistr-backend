package com.elmistr.backend.responses

import com.elmistr.backend.enums.OnlinePaymentStatus
import com.elmistr.backend.enums.PaymentGatewayType
import com.elmistr.backend.enums.PaymentMethod
import com.elmistr.backend.enums.PayoutKind
import com.elmistr.backend.enums.PayoutStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

/** Amounts are in EGP. */
data class OnlinePaymentResponse(
	val id: UUID,
	val paymentId: UUID,
	val bookingId: UUID,
	val way: PaymentMethod,
	val amount: Int,
	@field:Schema(description = "Only `PAID` when the payment company has said so. The page it sends the browser to at the end proves nothing")
	val status: OnlinePaymentStatus,
	@field:Schema(description = "The page to pay on, while it is `PENDING`")
	val checkoutUrl: String?,
	val expiresAt: Instant,
	val paidAt: Instant?,
	@field:Schema(description = "The last four digits of the card")
	val cardEnding: String?,
	@field:Schema(description = "The number of the payment company, to show as the receipt number")
	val receiptNumber: String?,
	@field:Schema(description = "It was paid too late or twice. The money goes back to the parent")
	val needsReview: Boolean,
)

/** For teachers and admins. */
data class OnlinePaymentRow(
	val payment: OnlinePaymentResponse,
	val teacher: PersonOption,
	val parent: PersonOption,
	val student: PersonOption,
	val gateway: PaymentGatewayType?,
)

/** How a payment was made online. */
data class PaidOnline(val way: PaymentMethod, val cardEnding: String?, val receiptNumber: String?)

data class WaysToPayResponse(
	@field:Schema(description = "At least one of these two is true")
	val cash: Boolean,
	@field:Schema(description = "Whether parents can pay online now. It needs a checked account, and a payment company that is switched on")
	val online: Boolean,
	@field:Schema(description = "Whether the teacher wants online payments")
	val wantsOnline: Boolean,
	@field:Schema(description = "Null until one was sent")
	val account: PayoutAccountResponse?,
)

data class PayoutAccountResponse(
	val kind: PayoutKind,
	@field:Schema(description = "The last four digits. The whole number is never sent back to the app")
	val ending: String,
	val holderName: String,
	val status: PayoutStatus,
	val rejectReason: String?,
	val sentAt: Instant,
	val checkedAt: Instant?,
)

/** For admins. */
data class PayoutAccountRow(val teacher: PersonOption, val account: PayoutAccountResponse, val merchantId: String?)

data class PayoutAccountDetails(
	val teacher: PersonOption,
	val account: PayoutAccountResponse,
	val merchantId: String?,
	val phone: String?,
	@field:Schema(description = "The whole number, to register the teacher with the payment company. Null when it cannot be read any more, and the teacher has to send it again")
	val number: String?,
)
