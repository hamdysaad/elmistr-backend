package com.elmistr.backend.responses

import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.enums.PlanPeriod
import com.elmistr.backend.enums.StorePurchaseStatus
import com.elmistr.backend.enums.StoreType
import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class StoreResponse(
	val type: StoreType,
	val active: Boolean,
	@field:Schema(description = "False while its details are missing. It cannot be switched on then")
	val ready: Boolean,
	@field:Schema(description = "Whether purchases without real money count")
	val allowsTests: Boolean,
	val fields: List<StoreFieldResponse>,
	@field:Schema(description = "Without the secrets, which are never sent back")
	val settings: Map<String, String>,
	@field:Schema(description = "To enter at the store, which sends news about purchases there. Null while the server does not know its own address (`PUBLIC_URL`)")
	val notificationUrl: String?,
	val lastUsedAt: Instant?,
	val lastFailedAt: Instant?,
	@field:Schema(description = "What went wrong at `lastFailedAt`")
	val lastError: String?,
)

data class StoreFieldResponse(val name: String, val secret: Boolean, val required: Boolean, @field:Schema(description = "The content of a file") val isFile: Boolean)

data class StoreSettingsResponse(
	val stores: List<StoreResponse>,
	@field:Schema(description = "What has to be made in each store, with exactly these IDs")
	val products: List<StoreProductResponse>,
)

data class StoreProductResponse(
	val id: String,
	val plan: PlanCode,
	@field:Schema(description = "`MONTH` is a subscription that renews. `SEASON` is bought once, and can be bought again: a consumable")
	val period: PlanPeriod,
	@field:Schema(description = "The plan for a season that it makes bigger, for the difference")
	val from: PlanCode?,
	@field:Schema(description = "What it costs by the prices of the plans here, in EGP. The store takes the price that is entered there")
	val price: Int,
)

/** For the app of a teacher. */
data class BuyingResponse(
	@field:Schema(description = "Where plans can be bought now. Empty means that only an admin can give one")
	val stores: List<StoreType>,
	@field:Schema(description = "Give this to the store when buying: as `obfuscatedAccountId` to Google Play, and as `appAccountToken` to the App Store. The purchase is then known as this teacher's, also when the app closes too early")
	val accountToken: UUID,
)

data class ConfirmedPurchaseResponse(
	@field:Schema(description = "`WAITING`: the store has no money yet, and the plan starts by itself when it comes. `FAILED`: it never came")
	val status: StorePurchaseStatus,
	@field:Schema(description = "Whether it gave the teacher a plan")
	val started: Boolean,
	@field:Schema(description = "It was paid, but the plan could not be started, for example without a season. An admin looks at it")
	val needsReview: Boolean,
	val plan: TeacherPlanResponse,
)

/** A receipt. */
data class PlanPaymentResponse(
	val id: UUID,
	@field:Schema(description = "Null when it was paid to an admin in cash")
	val store: StoreType?,
	val plan: PlanCode,
	val period: PlanPeriod,
	@field:Schema(description = "What the store took. Null when it does not tell")
	val amount: BigDecimal?,
	@field:Schema(description = "Such as `EGP`")
	val currency: String?,
	val paidAt: Instant,
	@field:Schema(description = "The number of the order at the store. Null for cash")
	val orderId: String?,
	val refundedAt: Instant?,
)

/** For admins. */
data class StorePurchaseResponse(
	val id: UUID,
	val teacher: PersonOption,
	val store: StoreType,
	val plan: PlanCode,
	val period: PlanPeriod,
	val status: StorePurchaseStatus,
	val renews: Boolean,
	@field:Schema(description = "Only for a month")
	val expiresAt: Instant?,
	@field:Schema(description = "Without real money")
	val isTest: Boolean,
	@field:Schema(description = "It was paid, but the plan could not be started or changed")
	val needsReview: Boolean,
	@field:Schema(description = "The latest first")
	val payments: List<PlanPaymentResponse>,
)
