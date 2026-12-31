package com.elmistr.backend

import com.elmistr.backend.entities.Season
import com.elmistr.backend.services.BookingService
import java.util.HexFormat
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.http.client.MockClientHttpRequest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.client.ExpectedCount
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

@SpringBootTest(properties = ["app.payments.public-url=https://elmistr.test"])
@AutoConfigureMockMvc
@Import(FakeSenderConfig::class, FakePaymobConfig::class)
@ActiveProfiles("test")
class OnlinePaymentTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	@Autowired lateinit var paymob: MockRestServiceServer
	@Autowired lateinit var bookings: BookingService
	private val api by lazy { ApiClient(mvc, json) }
	private val root by lazy { api.root() }
	private val today = Season.today()

	@BeforeEach
	fun setUp() {
		val path = "/api/payment-gateways/${api.call("GET", "/api/payment-gateways", token = root).expect(200).body!!["gateways"].values().single()["id"].asString()}"
		val keys = mapOf("publicKey" to "egy_pk_test_1", "secretKey" to "egy_sk_test_1", "hmacSecret" to SECRET, "cardIntegrationId" to "11", "storeIntegrationId" to "13")
		api.call("PATCH", path, mapOf("settings" to keys), root).expect(200)
		api.call("PUT", "$path/status", mapOf("active" to true), root).expect(200)
		paymob.reset()
	}

	@AfterEach
	fun tearDown() {
		db.update("update payment_gateways set active = false, settings = '{}', secrets = '', last_error = null")
	}

	private fun signIn(role: String): Pair<UUID, String> {
		val email = Unique.email()
		val id = api.createUser(role, email, Unique.phone(), token = root).expect(201).userId
		return id to api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
	}

	/** Has one group that meets twice a week from the day after tomorrow, for 100 a session in a term. */
	private inner class Teacher(checked: Boolean = true) {
		val token: String
		val id: UUID
		val group: UUID

		init {
			val (id, token) = signIn("TEACHER")
			this.id = id
			this.token = token
			api.call("PATCH", "/api/me/teacher/profile", mapOf("grades" to listOf("PREP_3")), token).expect(200)
			val price = mapOf("grade" to "PREP_3", "place" to "TEACHER_HOME", "oneSession" to 150, "severalSessions" to 120, "term" to 100, "fullYear" to 90)
			call("PUT", "places-and-prices", mapOf("places" to listOf(mapOf("place" to "TEACHER_HOME", "address" to "8 El Nasr Road")), "prices" to listOf(price))).expect(200)
			val season = call("POST", "seasons", mapOf("startDate" to "${today.minusDays(30)}", "endDate" to "${today.plusDays(300)}")).expect(201).body!!["id"].uuid()
			val slots = api.slotIds(season, listOf(3L, 5L).map { mapOf("day" to today.plusDays(it).dayOfWeek.name, "startTime" to "10:00", "minutes" to 60) }, token)
			group = call("POST", "seasons/$season/groups", mapOf("name" to "A", "grade" to "PREP_3", "place" to "TEACHER_HOME", "seats" to 1, "slotIds" to slots)).expect(201).body!!["id"].uuid()
			if (checked) {
				call("PUT", "payout-account", WALLET).expect(200)
				check(mapOf("approved" to true, "merchantId" to "5501")).expect(200)
			}
		}

		fun call(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/teacher/$path", body, token)
		fun check(body: Any) = api.call("PUT", "/api/payout-accounts/$id/check", body, root)
		fun students() = call("GET", "groups/$group").expect(200).body!!["students"].size()
	}

	private inner class Parent {
		val token: String = signIn("USER").second
		val child = call("POST", "children", mapOf("firstName" to "Omar", "lastName" to "Hassan", "grade" to "PREP_3", "schoolType" to "ARABIC")).expect(201).body!!["id"].uuid()

		fun call(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/$path", body, token)
		fun book(teacher: Teacher, payWith: String? = "ONLINE") =
			call("POST", "bookings", mapOf("teacherId" to teacher.id, "childId" to child, "groupId" to teacher.group, "length" to "TERM", "payWith" to payWith))
		fun booking(id: UUID) = call("GET", "bookings/$id").expect(200).body!!
		fun pay(payment: UUID, way: String = "CARD") = call("POST", "payments/$payment/online", mapOf("way" to way))
		fun online(id: UUID) = call("GET", "online-payments/$id").expect(200).body!!
	}

	private fun Teacher.accept(parent: Parent, payWith: String? = "ONLINE"): JsonNode =
		call("POST", "bookings/${parent.book(this, payWith).expect(201).body!!["booking"]["id"].asString()}/accept", emptyMap<String, Any>()).expect(200).body!!

	private val JsonNode.bookingId get() = this["booking"]["id"].uuid()
	private fun JsonNode.status() = this["booking"]["status"].asString()
	private fun JsonNode.payment(number: Int) = this["payments"].values().toList()[number - 1]

	/** What Paymob is sent next, which it answers with an order that is new. */
	private fun expectCheckout(times: Int = 1): Pair<List<JsonNode>, List<String>> {
		paymob.reset()
		val sent = mutableListOf<JsonNode>()
		val orders = List(times) { "${ORDERS.incrementAndGet()}" }
		for (order in orders) {
			paymob.expect(ExpectedCount.once(), requestTo("https://accept.paymob.com/v1/intention/"))
				.andExpect { sent.add(json.readTree((it as MockClientHttpRequest).bodyAsString)) }
				.andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("""{"intention_order_id":$order,"client_secret":"egy_csk_$order"}"""))
		}
		return sent to orders
	}

	/** Sent as Paymob does, signed with [secret]. */
	private fun news(order: String, amount: Int, success: Boolean = true, secret: String = SECRET, currency: String = "EGP"): Reply {
		val id = ORDERS.incrementAndGet()
		val signed = "${amount * 100}2026-12-31T10:00:00.000000${currency}falsefalse${id}11truefalsefalsefalsetruefalse${order}99false2346MasterCardcard$success"
		val hmac = Mac.getInstance("HmacSHA512").run { init(SecretKeySpec(secret.toByteArray(), "HmacSHA512")); HexFormat.of().formatHex(doFinal(signed.toByteArray())) }
		val body = mapOf(
			"type" to "TRANSACTION",
			"obj" to mapOf(
				"id" to id, "pending" to false, "amount_cents" to amount * 100, "success" to success, "is_auth" to false, "is_capture" to false, "is_standalone_payment" to true,
				"is_voided" to false, "is_refunded" to false, "is_3d_secure" to true, "integration_id" to 11, "has_parent_transaction" to false, "order" to mapOf("id" to order.toLong()),
				"created_at" to "2026-12-31T10:00:00.000000", "currency" to currency, "error_occured" to false, "owner" to 99,
				"source_data" to mapOf("pan" to "2346", "sub_type" to "MasterCard", "type" to "card"),
			),
		)
		return api.call("POST", "/api/payments/callbacks/PAYMOB?hmac=$hmac", body)
	}

	@Test
	fun `a parent pays a term online and the money goes to the teacher`() {
		val (teacher, parent) = Teacher() to Parent()
		assertEquals("[\"CASH\",\"ONLINE\"]", "${parent.call("GET", "bookings/options/${teacher.id}?childId=${parent.child}").expect(200).body!!["payWith"]}")
		assertEquals("[\"CARD\",\"STORE\"]", "${parent.call("GET", "payments/ways").expect(200).body}")
		val accepted = teacher.accept(parent)
		assertEquals(listOf("ACCEPTED", "ONLINE"), listOf(accepted.status(), accepted["booking"]["payWith"].asString()))
		assertFalse(accepted["booking"]["payBy"].isNull)
		// The seat is held until then.
		assertEquals(1, teacher.students())

		val payment = accepted.payment(1)["id"].uuid()
		val (sent, orders) = expectCheckout()
		parent.pay(payment, "WALLET").expect(503, "PAYMENT_UNAVAILABLE")
		Parent().pay(payment).expect(404, "PAYMENT_NOT_FOUND")
		val page = parent.pay(payment).expect(201).body!!
		assertEquals(listOf("PENDING", "800"), listOf(page["status"], page["amount"]).map { it.asString() })
		assertTrue(orders.single() in page["checkoutUrl"].asString())
		assertEquals("""[{"mid":5501,"amount_cents":80000,"description":"Elmistr, payment 1"}]""", "${sent.single()["split_amounts"]}")
		assertEquals("https://elmistr.test/api/payments/callbacks/PAYMOB", sent.single()["notification_url"].asString())
		assertFalse("Omar" in "${sent.single()}")
		// Asking again makes no second page.
		assertEquals(page["id"], parent.pay(payment).expect(201).body!!["id"])

		val id = page["id"].uuid()
		news(orders.single(), 800, secret = "wrong").expect(400, "INVALID_PAYMENT_CALLBACK")
		news("1", 800).expect(200)
		news(orders.single(), 800, success = false).expect(200)
		assertEquals("PENDING", parent.online(id)["status"].asString())
		assertEquals("ACCEPTED", parent.booking(accepted.bookingId).status())
		repeat(2) { news(orders.single(), 800).expect(200) }
		assertEquals(listOf("PAID", "2346", "false"), listOf("status", "cardEnding", "needsReview").map { parent.online(id)[it].asString() })
		assertTrue(parent.online(id)["checkoutUrl"].isNull)
		val confirmed = parent.booking(accepted.bookingId)
		assertEquals("CONFIRMED", confirmed.status())
		assertTrue(confirmed["booking"]["payBy"].isNull)
		assertEquals(listOf("PAID", "ONLINE"), listOf("status", "method").map { confirmed.payment(1)[it].asString() })
		assertEquals("CARD", confirmed.payment(1)["online"]["way"].asString())
		assertTrue(confirmed.payment(1)["markedBy"].isNull)

		parent.pay(payment).expect(409, "PAYMENT_NOT_DUE")
		teacher.call("DELETE", "payments/$payment/paid").expect(409, "PAYMENT_ONLINE")
		assertEquals(1, teacher.call("GET", "online-payments").expect(200).body!!["totalItems"].asInt())
		assertEquals(800, teacher.call("GET", "payments/totals").expect(200).body!!["received"].asInt())
		// The next one can also be paid in cash.
		assertEquals("CASH", teacher.call("POST", "payments/${confirmed.payment(2)["id"].asString()}/paid").expect(200).body!!.payment(2)["method"].asString())
	}

	@Test
	fun `a booking that is not paid in time gives the seat back`() {
		val (teacher, parent) = Teacher() to Parent()
		val accepted = teacher.accept(parent)
		val id = accepted.bookingId
		val payment = accepted.payment(1)["id"].uuid()
		val (_, orders) = expectCheckout()
		val page = parent.pay(payment).expect(201).body!!["id"].uuid()
		fun late(minutes: Int) = db.update("update bookings set pay_by = timestampadd(minute, ?, localtimestamp) where id = ?", -minutes - OFFSET_MINUTES, "$id")
		bookings.closeUnpaid(id)
		assertEquals("ACCEPTED", parent.booking(id).status())
		// The payment company gets a few minutes to tell us.
		late(5)
		parent.pay(payment).expect(409, "BOOKING_CLOSED")
		bookings.closeUnpaid(id)
		assertEquals("ACCEPTED", parent.booking(id).status())
		late(15)
		assertTrue(id in bookings.findUnpaid())
		bookings.closeUnpaid(id)
		assertEquals("NOT_PAID", parent.booking(id).status())
		assertEquals(0, teacher.students())
		parent.book(teacher).expect(201)

		// Money that comes after that has to go back.
		news(orders.single(), 800).expect(200)
		assertEquals("NOT_PAID", parent.booking(id).status())
		assertTrue(parent.online(page)["needsReview"].asBoolean())
		assertEquals(0, teacher.call("GET", "online-payments").expect(200).body!!["totalItems"].asInt())
		fun review() = api.call("GET", "/api/online-payments?needsReview=true&teacherId=${teacher.id}", token = root).expect(200).body!!["totalItems"].asInt()
		assertEquals(1, review())
		api.call("PUT", "/api/online-payments/$page/reviewed", token = root).expect(200)
		assertEquals(0, review())
	}

	@Test
	fun `money that comes twice or is not the right amount is looked at by an admin`() {
		val (teacher, parent) = Teacher() to Parent()
		val accepted = teacher.accept(parent, payWith = null)
		assertTrue(accepted["booking"]["payBy"].isNull)
		val first = accepted.payment(1)["id"].uuid()
		val (_, orders) = expectCheckout(times = 2)
		// Also for a booking that began in cash.
		val pages = listOf("CARD", "STORE").map { parent.pay(first, it).expect(201).body!!["id"].uuid() }
		val pool = Executors.newFixedThreadPool(2)
		try {
			pool.invokeAll(orders.map { Callable { news(it, 800) } }).forEach { it.get().expect(200) }
		} finally {
			pool.shutdown()
		}
		assertEquals(listOf(false, true), pages.map { parent.online(it)["needsReview"].asBoolean() }.sorted())
		assertEquals(800, parent.booking(accepted.bookingId)["booking"]["paid"].asInt())

		val second = accepted.payment(2)["id"].uuid()
		val (_, more) = expectCheckout()
		val page = parent.pay(second).expect(201).body!!["id"].uuid()
		news(more.single(), 1).expect(200)
		assertTrue(parent.online(page)["needsReview"].asBoolean())
		assertEquals("DUE", parent.booking(accepted.bookingId).payment(2)["status"].asString())
	}

	@Test
	fun `a session missed while the parent pays is taken off the payment after it`() {
		val (teacher, parent) = Teacher() to Parent()
		val accepted = teacher.accept(parent)
		val (_, orders) = expectCheckout()
		parent.pay(accepted.payment(1)["id"].uuid()).expect(201)
		// As if a session was missed since the page was opened.
		db.update("update payments set missed = 1, amount = 700 where id = ?", accepted.payment(1)["id"].asString())
		news(orders.single(), 800).expect(200)
		val paid = parent.booking(accepted.bookingId).payment(1)
		assertEquals(listOf("PAID", "0", "800"), listOf("status", "missed", "amount").map { paid[it].asString() })
	}

	@Test
	fun `teachers can only be paid online after their account is checked`() {
		val (teacher, parent) = Teacher(checked = false) to Parent()
		fun ways() = teacher.call("GET", "ways-to-pay").expect(200).body!!
		fun shown() = listOf("cash", "online").map { ways()[it].asBoolean() }
		assertEquals(listOf(true, false), shown())
		parent.book(teacher).expect(409, "PAYMENT_WAY_OFF")
		teacher.call("PUT", "ways-to-pay", mapOf("cash" to true, "online" to true)).expect(409, "PAYOUT_ACCOUNT_NOT_CHECKED")
		teacher.call("PUT", "payout-account", WALLET + ("number" to "0220001111")).expect(400, "INVALID_WALLET")
		teacher.call("PUT", "payout-account", WALLET + mapOf("kind" to "BANK", "number" to "EG380019000500000000263180003")).expect(400, "INVALID_IBAN")
		val sent = teacher.call("PUT", "payout-account", WALLET).expect(200).body!!
		assertEquals(listOf("CHECKING", "5678"), listOf("status", "ending").map { sent["account"][it].asString() })
		assertFalse("01012345678" in "$sent" || "1012345678" in db.queryForObject("select number from payout_accounts where teacher_id = ?", String::class.java, "${teacher.id}")!!)
		parent.book(teacher).expect(409, "PAYMENT_WAY_OFF")

		teacher.check(mapOf("approved" to true)).expect(400, "VALIDATION_FAILED")
		teacher.check(mapOf("approved" to false)).expect(400, "VALIDATION_FAILED")
		teacher.check(mapOf("approved" to false, "reason" to "The name is not the same")).expect(200)
		assertEquals("The name is not the same", ways()["account"]["rejectReason"].asString())
		assertEquals("+201012345678", api.call("GET", "/api/payout-accounts/${teacher.id}", token = root).expect(200).body!!["number"].asString())
		teacher.check(mapOf("approved" to true, "merchantId" to "77")).expect(200)
		assertEquals(listOf(true, true), shown())
		teacher.call("PUT", "ways-to-pay", mapOf("cash" to false, "online" to false)).expect(400, "VALIDATION_FAILED")
		teacher.call("PUT", "ways-to-pay", mapOf("cash" to false, "online" to true)).expect(200)
		assertEquals(listOf(false, true), shown())
		parent.book(teacher, "CASH").expect(409, "PAYMENT_WAY_OFF")
		val accepted = teacher.accept(parent)

		// Another account is checked again, and cash works until then.
		teacher.call("PUT", "payout-account", WALLET + mapOf("kind" to "BANK", "number" to "eg38 0019 0005 0000 0000 2631 8000 2")).expect(200)
		assertEquals(listOf(true, false), shown())
		parent.pay(accepted.payment(1)["id"].uuid()).expect(409, "PAYMENT_WAY_OFF")

		val (_, admin) = signIn("ADMIN")
		assertTrue(api.call("GET", "/api/payout-accounts?status=CHECKING", token = admin).expect(200).body!!["items"].values().any { it["teacher"]["id"].asString() == "${teacher.id}" })
		api.call("GET", "/api/payout-accounts/${teacher.id}", token = admin).expect(403)
		api.call("PUT", "/api/payout-accounts/${teacher.id}/check", mapOf("approved" to true, "merchantId" to "1"), admin).expect(403)
	}

	private companion object {
		const val SECRET = "test-hmac-secret"
		val WALLET = mapOf("kind" to "WALLET", "number" to "010 1234 5678", "holderName" to "Mariam Adel")
		val ORDERS = AtomicInteger(1000)
		/** The database counts in the time of this computer, and we in UTC. */
		val OFFSET_MINUTES = java.time.ZonedDateTime.now().offset.totalSeconds / 60
	}
}
