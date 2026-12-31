package com.elmistr.backend.services.stores

import com.elmistr.backend.enums.PlanPeriod
import com.elmistr.backend.enums.StorePurchaseStatus
import com.elmistr.backend.enums.StoreType
import java.math.BigDecimal
import java.time.Instant
import java.util.Base64
import java.util.UUID

/** Talks to one store. [settings] always has the required fields of its type. Every call can fail with any exception. */
interface StoreClient {
	val type: StoreType

	/** The names of the settings that cannot be used, such as a file that is not a key. */
	fun findInvalid(settings: Map<String, String>): Set<String>

	/** Asks the store. [key] comes from the app or a notification, and proves nothing by itself. Null when the store does not know it. */
	fun find(settings: Map<String, String>, key: String, period: PlanPeriod): StoreState?

	/** Tells the store that the teacher got it. A season can then be bought again. */
	fun finish(settings: Map<String, String>, state: StoreState)

	fun isRefunded(settings: Map<String, String>, orderId: String): Boolean

	/** What a notification is about. Null when it is about nothing that matters here. */
	fun read(body: String): StoreNews?
}

/** What the store says about a purchase now. */
class StoreState(
	/** Stays the same when a month renews. */
	val key: String,
	/** The teacher that the app gave to the store. Null when it did not. */
	val accountId: UUID?,
	val productId: String,
	val status: StorePurchaseStatus,
	/** Only for a month. */
	val expiresAt: Instant?,
	val renews: Boolean,
	val isTest: Boolean,
	/** The latest that was paid. */
	val order: StoreOrder?,
	/** Whether the store waits for [StoreClient.finish]. */
	val isUnfinished: Boolean = false,
	/** The [key] of the month before a change to another plan. */
	val replaces: String? = null,
)

class StoreOrder(val id: String, val paidAt: Instant, val amount: BigDecimal?, val currency: String?, val isRefunded: Boolean)

class StoreNews(val key: String, val period: PlanPeriod, val refundedOrder: String? = null)

/** The bytes of a private key in a PEM file. */
internal fun pemBytes(pem: String): ByteArray = Base64.getDecoder().decode(pem.replace(Regex("-----[A-Z ]+-----|\\s"), ""))
