package com.elmistr.backend.services.payments

import com.elmistr.backend.enums.PaymentGatewayType
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.util.UriComponentsBuilder
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.security.MessageDigest
import java.util.HexFormat
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Paymob's Intention API, with its own page ("Unified Checkout") to pay on. */
@Component
class PaymobClient(private val http: RestClient, private val json: JsonMapper) : PaymentGatewayClient {
	override val type = PaymentGatewayType.PAYMOB

	override fun create(settings: Map<String, String>, order: PaymentOrder): Checkout {
		val cents = order.amount * 100L
		val integration = settings.getValue(type.methods.getValue(order.method)).toLong()
		val answer = http.post()
			.uri("https://accept.paymob.com/v1/intention/")
			.header(HttpHeaders.AUTHORIZATION, "Token ${settings.getValue("secretKey")}")
			.contentType(MediaType.APPLICATION_JSON)
			.body(
				mapOf(
					"amount" to cents,
					"currency" to CURRENCY,
					"payment_methods" to listOf(integration),
					"items" to listOf(mapOf("name" to order.title, "amount" to cents, "description" to order.title, "quantity" to 1)),
					"billing_data" to mapOf(
						"first_name" to order.firstName, "last_name" to order.lastName, "phone_number" to order.phone,
						"email" to (order.email ?: NOT_KNOWN), "country" to "EGY",
					) + listOf("city", "state", "street", "building", "floor", "apartment").associateWith { NOT_KNOWN },
					// Paymob sends it to the account of the teacher ("Split Amount"), which it has to switch on for our account.
					"split_amounts" to listOf(mapOf("mid" to order.merchantId.toLong(), "amount_cents" to cents, "description" to order.title)),
					"special_reference" to "${order.reference}",
					"expiration" to order.seconds,
					"notification_url" to order.callbackUrl,
					"redirection_url" to order.returnUrl,
				),
			)
			.retrieve().body(JsonNode::class.java)
		val orderId = answer?.get("intention_order_id").text()
		val clientSecret = answer?.get("client_secret").text()
		check(orderId.isNotEmpty() && clientSecret.isNotEmpty()) { "The answer has no intention_order_id or client_secret" }
		val url = UriComponentsBuilder.fromUriString("https://eg.checkout.paymob.com/")
			.queryParam("publicKey", "{key}").queryParam("clientSecret", "{secret}").encode()
			.buildAndExpand(settings.getValue("publicKey"), clientSecret).toUriString()
		return Checkout(orderId, url)
	}

	/**
	 * The signature covers the number of the order, but not our own reference (`merchant_order_id`). The payer's browser
	 * gets a signature too, so only the order number may decide which payment this is about.
	 */
	override fun read(settings: Map<String, String>, body: String, signature: String?): PaymentNews? {
		val message = runCatching { json.readTree(body) }.getOrNull()
		val transaction = message?.get("obj")?.takeIf { it.isObject } ?: return null
		// The others, such as a saved card, are signed in another way.
		if (message.get("type").text() != "TRANSACTION") return PaymentNews.Other
		val order = transaction.get("order")
		val orderId = (if (order?.isObject == true) order.get("id") else order).text()
		val source = transaction.get("source_data")
		val signed = SIGNED.joinToString("") { name ->
			when (name) {
				"order.id" -> orderId
				"source_data.pan", "source_data.sub_type", "source_data.type" -> source?.get(name.substringAfter('.')).text()
				else -> transaction.get(name).text()
			}
		}
		if (!isSignature(signed, settings.getValue("hmacSecret"), signature)) return null

		fun has(name: String) = transaction.get(name).text() == "true"
		// Money that went back is sorted out by an admin.
		if (has("pending") || has("is_voided") || has("is_refunded") || orderId.isEmpty()) return PaymentNews.Other
		return PaymentNews.Result(
			orderId, transaction.get("id").text(), has("success") && !has("error_occured"), transaction.get("amount_cents").text().toLongOrNull() ?: 0,
			transaction.get("currency").text(), source?.takeIf { it.get("type").text() == "card" }?.get("pan").text().takeLast(4).takeIf { CARD_ENDING.matches(it) },
		)
	}

	override fun isTest(settings: Map<String, String>) = "_test_" in settings["publicKey"].orEmpty()

	private fun isSignature(text: String, secret: String, signature: String?): Boolean {
		val expected = Mac.getInstance("HmacSHA512").run { init(SecretKeySpec(secret.toByteArray(), "HmacSHA512")); doFinal(text.toByteArray()) }
		return MessageDigest.isEqual(HexFormat.of().formatHex(expected).toByteArray(), signature.orEmpty().lowercase().toByteArray())
	}

	/** As Paymob writes it in the text that it signs. */
	private fun JsonNode?.text(): String = if (this == null || isNull || isContainer) "" else asString()

	private companion object {
		const val CURRENCY = "EGP"
		/** Paymob wants an address, which we do not ask for. */
		const val NOT_KNOWN = "NA"
		val CARD_ENDING = Regex("[0-9]{4}")
		/** In the order in which they are signed. */
		val SIGNED = listOf(
			"amount_cents", "created_at", "currency", "error_occured", "has_parent_transaction", "id", "integration_id", "is_3d_secure", "is_auth",
			"is_capture", "is_refunded", "is_standalone_payment", "is_voided", "order.id", "owner", "pending", "source_data.pan", "source_data.sub_type",
			"source_data.type", "success",
		)
	}
}
