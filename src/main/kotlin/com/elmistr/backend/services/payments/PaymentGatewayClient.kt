package com.elmistr.backend.services.payments

import com.elmistr.backend.enums.PaymentGatewayType
import com.elmistr.backend.enums.PaymentMethod
import java.util.UUID

/** Talks to one company that takes payments. [settings] always has the required fields of its type. */
interface PaymentGatewayClient {
	val type: PaymentGatewayType

	/** Prepares a page on which it can be paid. Fails with any exception. */
	fun create(settings: Map<String, String>, order: PaymentOrder): Checkout

	/** What a callback says. Null when its signature is wrong, so anyone could have sent it. */
	fun read(settings: Map<String, String>, body: String, signature: String?): PaymentNews?

	fun isTest(settings: Map<String, String>): Boolean
}

class PaymentOrder(
	/** Ours. */
	val reference: UUID,
	/** In EGP. */
	val amount: Int,
	/** The number of the gateway for the teacher, who gets the whole [amount] less its fee. */
	val merchantId: String,
	val method: PaymentMethod,
	val title: String,
	val firstName: String,
	val lastName: String,
	val phone: String,
	val email: String?,
	val seconds: Long,
	/** Where the gateway tells us what happened. */
	val callbackUrl: String,
	/** Where the browser goes at the end. That says nothing about whether it was paid. */
	val returnUrl: String,
)

/** [orderId] is the number of the gateway. */
class Checkout(val orderId: String, val url: String)

sealed interface PaymentNews {
	/** Something that changes no payment, for example that one is still being worked on. */
	data object Other : PaymentNews

	class Result(
		val orderId: String,
		val transactionId: String,
		val paid: Boolean,
		/** In piasters. */
		val cents: Long,
		val currency: String,
		val cardEnding: String?,
	) : PaymentNews
}
