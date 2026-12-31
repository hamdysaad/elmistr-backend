package com.elmistr.backend.services

import com.elmistr.backend.services.payments.PaymentNews
import com.elmistr.backend.services.payments.PaymobClient
import org.junit.jupiter.api.Test
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class PaymobClientTests {
	private val client = PaymobClient(RestClient.create(), JsonMapper.builder().build())
	private val settings = mapOf("hmacSecret" to "key")

	/** The text of the example in Paymob's documentation, signed with another key because theirs is not published. */
	@Test
	fun `a callback is signed as Paymob documents it`() {
		val text = "1000002024-06-13T11:33:44.592345EGPfalsefalse1920364654097558truefalsefalsefalsetruefalse217503754302852false2346MasterCardcardtrue"
		val body = """{"type":"TRANSACTION","obj":{"id":192036465,"pending":false,"amount_cents":100000,"success":true,"is_auth":false,"is_capture":false,
			"is_standalone_payment":true,"is_voided":false,"is_refunded":false,"is_3d_secure":true,"integration_id":4097558,"has_parent_transaction":false,
			"order":{"id":217503754,"merchant_order_id":null},"created_at":"2024-06-13T11:33:44.592345","currency":"EGP","error_occured":false,"owner":302852,
			"source_data":{"pan":"2346","type":"card","sub_type":"MasterCard"}}}"""
		val hmac = javax.crypto.Mac.getInstance("HmacSHA512").run { init(javax.crypto.spec.SecretKeySpec("key".toByteArray(), "HmacSHA512")); doFinal(text.toByteArray()) }
		val news = assertIs<PaymentNews.Result>(client.read(settings, body, java.util.HexFormat.of().formatHex(hmac)))
		assertEquals(listOf("217503754", "192036465", true, 100000L, "EGP", "2346"), listOf(news.orderId, news.transactionId, news.paid, news.cents, news.currency, news.cardEnding))
		for (wrong in listOf(null, "", "00")) assertNull(client.read(settings, body, wrong))
		assertNull(client.read(settings, body.replace("100000", "1"), java.util.HexFormat.of().formatHex(hmac)))
		for (broken in listOf("", "[]", "{}", "no")) assertNull(client.read(settings, broken, "00"))
	}
}
