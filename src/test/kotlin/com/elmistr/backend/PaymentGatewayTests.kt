package com.elmistr.backend

import com.elmistr.backend.enums.PaymentGatewayType
import com.elmistr.backend.enums.PaymentMethod
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.services.PaymentGatewayService
import com.elmistr.backend.services.payments.PaymentOrder
import java.util.UUID
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.http.client.MockClientHttpRequest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.client.ExpectedCount
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.servlet.MockMvc
import org.springframework.web.client.RestClient
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

/** Stands for the server of Paymob. */
@TestConfiguration
class FakePaymobConfig {
	private val builder = RestClient.builder()
	private val server = MockRestServiceServer.bindTo(builder).build()

	@Bean fun paymobServer() = server
	@Bean @Primary fun fakeRestClient(): RestClient = builder.build()
}

@SpringBootTest(properties = ["app.payments.public-url=https://elmistr.test"])
@AutoConfigureMockMvc
@Import(FakeSenderConfig::class, FakePaymobConfig::class)
@ActiveProfiles("test")
class PaymentGatewayTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	@Autowired lateinit var paymob: MockRestServiceServer
	@Autowired lateinit var gateways: PaymentGatewayService
	private val api by lazy { ApiClient(mvc, json) }
	private val root by lazy { api.root() }
	private val path by lazy { "/api/payment-gateways/${gateway()["id"].asString()}" }
	private val keys = mapOf("publicKey" to "egy_pk_test_1", "secretKey" to "egy_sk_test_1", "hmacSecret" to "test-hmac-secret", "cardIntegrationId" to "11", "storeIntegrationId" to "13")

	@BeforeEach fun setUp() = paymob.reset()

	@AfterEach
	fun tearDown() {
		db.update("update payment_gateways set active = false, settings = '{}', secrets = '', last_error = null")
	}

	private fun gateway() = api.call("GET", "/api/payment-gateways", token = root).expect(200).body!!["gateways"].values().single()

	private fun switchOn() {
		api.call("PATCH", path, mapOf("settings" to keys), root).expect(200)
		api.call("PUT", "$path/status", mapOf("active" to true), root).expect(200)
	}

	private fun checkout(method: PaymentMethod = PaymentMethod.CARD) = gateways.checkout({ callbackUrl, returnUrl ->
		PaymentOrder(UUID.randomUUID(), 1200, "5501", method, "Elmistr", "Mona", "Hassan", "+201012345678", null, 3600, callbackUrl, returnUrl)
	}, method)

	@Test
	fun `a payment goes to a gateway that is on and can do it`() {
		assertNull(checkout())
		api.call("PUT", "$path/status", mapOf("active" to true), root).expect(409, "PAYMENT_GATEWAY_NOT_READY")
		switchOn()
		assertEquals(listOf(PaymentMethod.CARD, PaymentMethod.STORE), gateways.methods())
		assertNull(checkout(PaymentMethod.WALLET))

		lateinit var sent: JsonNode
		paymob.expect(ExpectedCount.once(), requestTo("https://accept.paymob.com/v1/intention/"))
			.andExpect(header("Authorization", "Token egy_sk_test_1"))
			.andExpect { sent = json.readTree((it as MockClientHttpRequest).bodyAsString) }
			.andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("""{"id":"pi_1","intention_order_id":77,"client_secret":"egy_csk_77"}"""))
		val (type, made) = checkNotNull(checkout())
		assertEquals(listOf("PAYMOB", "77", "https://eg.checkout.paymob.com/?publicKey=egy_pk_test_1&clientSecret=egy_csk_77"), listOf(type.name, made.orderId, made.url))
		assertEquals(listOf("120000", "EGP", "3600"), listOf("amount", "currency", "expiration").map { sent[it].asString() })
		assertEquals("[11]", "${sent["payment_methods"]}")
		assertFailsWith<BadRequestException> { gateways.read(PaymentGatewayType.PAYMOB, "{}", "0".repeat(128)) }
	}

	@Test
	fun `a refusal of Paymob is recorded without its keys`() {
		switchOn()
		paymob.expect(requestTo("https://accept.paymob.com/v1/intention/")).andRespond(withStatus(HttpStatus.NOT_FOUND).body("""{"detail":"Integration ID does not exist"}"""))
		assertNull(checkout())
		val gateway = gateway()
		assertContains(gateway["lastError"].asString(), "Integration ID does not exist")
		assertTrue(listOf("active", "ready", "testMode").all { gateway[it].asBoolean() })
		assertNull(gateway["settings"]["secretKey"])
		assertFalse("egy_sk_test_1" in "$gateway" || "test-hmac-secret" in "$gateway")
		assertFalse("egy_sk_test_1" in db.queryForObject("select secrets from payment_gateways", String::class.java)!!)
	}

	@Test
	fun `admins see the gateways and only a super admin changes them`() {
		val email = Unique.email()
		api.createUser("ADMIN", email, token = root).expect(201)
		val admin = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
		assertTrue(api.call("GET", "/api/payment-gateways", token = admin).expect(200).body!!["canReceive"].asBoolean())
		api.call("PATCH", path, mapOf("settings" to keys), admin).expect(403)
		api.call("PUT", "$path/status", mapOf("active" to true), admin).expect(403)
		api.call("PATCH", path, mapOf("settings" to keys + ("cardIntegrationId" to "abc")), root).expect(400, "VALIDATION_FAILED")
		api.call("PUT", "/api/payment-gateways/order", mapOf("gateways" to listOf(UNKNOWN)), root).expect(400, "INVALID_GATEWAY_ORDER")
	}
}
