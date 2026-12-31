package com.elmistr.backend

import com.elmistr.backend.entities.Season
import com.elmistr.backend.services.StorePurchaseService
import com.elmistr.backend.services.stores.StoreProduct
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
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
import org.springframework.mock.http.client.MockClientHttpResponse
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.web.client.RestClient
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

/** Stands for the servers of Google and Apple. */
class FakeStores(private val json: JsonMapper) {
	/** By the end of its address. */
	val answers = ConcurrentHashMap<String, Any>()
	val calls = CopyOnWriteArrayList<String>()
	val tokens = CopyOnWriteArrayList<String>()
	@Volatile var isDown = false

	fun answer(method: String, url: String, authorization: String?): MockClientHttpResponse {
		calls += "$method $url"
		authorization?.let { tokens += it }
		val found = when {
			isDown -> null
			url == "https://oauth2.googleapis.com/token" -> mapOf("access_token" to "google-token", "expires_in" to 3600)
			method == "POST" -> emptyMap<String, String>()
			else -> answers.entries.find { url.endsWith(it.key) }?.value
		}
		val status = if (isDown) HttpStatus.INTERNAL_SERVER_ERROR else if (found == null) HttpStatus.NOT_FOUND else HttpStatus.OK
		return MockClientHttpResponse(json.writeValueAsBytes(found ?: mapOf("error" to "no")), status).apply { headers.contentType = MediaType.APPLICATION_JSON }
	}
}

@TestConfiguration
class FakeStoresConfig {
	@Bean fun fakeStores(json: JsonMapper) = FakeStores(json)

	@Bean @Primary
	fun fakeStoresRestClient(stores: FakeStores): RestClient = RestClient.builder()
		.requestInterceptor { request, _, _ -> stores.answer(request.method.name(), "${request.uri}", request.headers.getFirst("Authorization")) }.build()
}

@SpringBootTest(properties = ["app.payments.public-url=https://elmistr.test"])
@AutoConfigureMockMvc
@Import(FakeSenderConfig::class, FakeStoresConfig::class)
@ActiveProfiles("test")
class StorePlanTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	@Autowired lateinit var stores: FakeStores
	@Autowired lateinit var purchases: StorePurchaseService
	private val api by lazy { ApiClient(mvc, json) }
	private val root by lazy { api.root() }
	private val today = Season.today()
	private val seasonEnd = today.plusDays(100)

	@BeforeEach
	fun setUp() {
		stores.answers.clear()
		stores.calls.clear()
		stores.isDown = false
		set("GOOGLE_PLAY", mapOf("packageName" to "com.elmistr.teacher", "serviceAccount" to GOOGLE_KEY)).expect(200)
		set("APP_STORE", mapOf("bundleId" to "com.elmistr.teacher", "issuerId" to "57246542-96fe-1a63-e053-0824d011072a", "keyId" to "2X9R4HXF34", "privateKey" to APPLE_KEY)).expect(200)
		for (store in listOf("GOOGLE_PLAY", "APP_STORE")) api.call("PUT", "/api/stores/$store/status", mapOf("active" to true), root).expect(200)
	}

	@AfterEach
	fun tearDown() {
		db.update("update store_accounts set active = false, allows_tests = false, settings = '{}', secrets = '', last_error = null")
	}

	private fun set(store: String, settings: Map<String, String>) = api.call("PATCH", "/api/stores/$store", mapOf("settings" to settings), root)

	private inner class Teacher(season: Boolean = true) {
		val id: UUID
		val token: String

		init {
			val email = Unique.email()
			id = api.createUser("TEACHER", email, Unique.phone(), token = root).expect(201).userId
			token = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
			if (season) season(today.minusDays(10), seasonEnd)
		}

		fun season(start: LocalDate, end: LocalDate) = call("POST", "seasons", mapOf("startDate" to "$start", "endDate" to "$end")).expect(201)
		fun call(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/teacher/$path", body, token)
		fun buy(product: String, token: String, store: String = "GOOGLE_PLAY") = call("POST", "plan/purchases", mapOf("store" to store, "productId" to product, "token" to token))
		fun plan() = call("GET", "plan").expect(200).body!!
		fun shown() = plan().let { listOf(it["plan"]["code"], it["period"], it["endDate"]).map { value -> if (value.isNull) null else value.asString() } }
		fun products(plan: String) = call("GET", "plans").expect(200).body!!.values().single { it["code"].asString() == plan }
			.let { listOf(it["monthProduct"], it["seasonProduct"]).map { value -> if (value.isNull) null else value.asString() } }
		fun receipts() = call("GET", "plan/payments").expect(200).body!!["items"].values().toList()
	}

	private fun day(moment: Instant) = "${Season.dayOf(moment)}"
	private fun inDays(days: Long) = Instant.now().plus(days, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS)
	private fun newId() = "${UUID.randomUUID()}"

	private fun googleOrder(id: String, pounds: Int, state: String = "PROCESSED") {
		stores.answers["/orders/$id"] = mapOf("orderId" to id, "state" to state, "createTime" to "${Instant.now()}", "total" to mapOf("currencyCode" to "EGP", "units" to "$pounds", "nanos" to 990_000_000))
	}

	private fun googleMonth(token: String, teacher: UUID?, product: String, order: String?, expires: Instant, state: String = "ACTIVE", renews: Boolean = true, replaces: String? = null, isAcknowledged: Boolean = false, isTest: Boolean = false) {
		stores.answers["/subscriptionsv2/tokens/$token"] = listOfNotNull(
			"subscriptionState" to "SUBSCRIPTION_STATE_$state",
			"acknowledgementState" to if (isAcknowledged) "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED" else "ACKNOWLEDGEMENT_STATE_PENDING",
			teacher?.let { "externalAccountIdentifiers" to mapOf("obfuscatedExternalAccountId" to "$it") },
			replaces?.let { "linkedPurchaseToken" to it },
			if (isTest) "testPurchase" to emptyMap<String, String>() else null,
			"lineItems" to listOf(mapOf("productId" to product, "expiryTime" to "$expires", "autoRenewingPlan" to mapOf("autoRenewEnabled" to renews)) + (order?.let { mapOf("latestSuccessfulOrderId" to it) } ?: emptyMap())),
		).toMap()
	}

	private fun googleSeason(token: String, teacher: UUID, product: String, order: String, state: String = "PURCHASED", isConsumed: Boolean = false) {
		stores.answers["/productsv2/tokens/$token"] = mapOf(
			"purchaseStateContext" to mapOf("purchaseState" to state), "orderId" to order, "obfuscatedExternalAccountId" to "$teacher",
			"productLineItem" to listOf(mapOf("productId" to product, "productOfferDetails" to mapOf("consumptionState" to "CONSUMPTION_STATE_${if (isConsumed) "CONSUMED" else "YET_TO_BE_CONSUMED"}"))),
		)
	}

	private fun signed(content: Map<String, Any?>) = "e30." + Base64.getUrlEncoder().withoutPadding().encodeToString(json.writeValueAsBytes(content.filterValues { it != null })) + ".c2ln"

	private fun appleTransaction(id: String, first: String, teacher: UUID, product: String, expires: Instant?, price: Int, revoked: Boolean = false, bundle: String = "com.elmistr.teacher") = signed(
		mapOf(
			"transactionId" to id, "originalTransactionId" to first, "bundleId" to bundle, "productId" to product, "appAccountToken" to "$teacher", "price" to price * 1000, "currency" to "EGP",
			"type" to if (expires == null) "Consumable" else "Auto-Renewable Subscription", "purchaseDate" to Instant.now().toEpochMilli(), "expiresDate" to expires?.toEpochMilli(),
			"revocationDate" to if (revoked) Instant.now().toEpochMilli() else null,
		),
	)

	private fun appleMonth(id: String, first: String, teacher: UUID, product: String, expires: Instant, price: Int, status: Int = 1, host: String = "api.storekit.apple.com", grace: Instant? = null) {
		val transaction = appleTransaction(id, first, teacher, product, expires, price)
		stores.answers["$host/inApps/v1/transactions/$id"] = mapOf("signedTransactionInfo" to transaction)
		val renewal = signed(mapOf("autoRenewStatus" to if (status == 1) 1 else 0, "gracePeriodExpiresDate" to grace?.toEpochMilli()))
		stores.answers["$host/inApps/v1/subscriptions/$first"] =
			mapOf("data" to listOf(mapOf("lastTransactions" to listOf(mapOf("originalTransactionId" to first, "status" to status, "signedTransactionInfo" to transaction, "signedRenewalInfo" to renewal)))))
	}

	private fun address(store: String) = api.call("GET", "/api/stores", token = root).expect(200).body!!["stores"].values().single { it["type"].asString() == store }["notificationUrl"].asString().removePrefix("https://elmistr.test")
	private fun googleNews(content: Map<String, Any>, address: String = address("GOOGLE_PLAY")) =
		api.call("POST", address, mapOf("message" to mapOf("data" to Base64.getEncoder().encodeToString(json.writeValueAsBytes(content)), "messageId" to "1"), "subscription" to "s"))
	private fun monthNews(token: String) = googleNews(mapOf("version" to "1.0", "subscriptionNotification" to mapOf("purchaseToken" to token, "notificationType" to 2)))
	private fun appleNews(type: String, transaction: String) = api.call("POST", address("APP_STORE"), mapOf("signedPayload" to signed(mapOf("notificationType" to type, "data" to mapOf("signedTransactionInfo" to transaction)))))
	private fun review(teacher: Teacher) = api.call("GET", "/api/store-purchases?needsReview=true&teacherId=${teacher.id}", token = root).expect(200).body!!["items"].values().toList()

	@Test
	fun `a season is bought once and moved to a bigger plan for the difference`() {
		val teacher = Teacher()
		val buying = teacher.call("GET", "plan/stores").expect(200).body!!
		assertEquals(listOf("[\"GOOGLE_PLAY\",\"APP_STORE\"]", "${teacher.id}"), listOf("${buying["stores"]}", buying["accountToken"].asString()))
		assertEquals(listOf<String?>("start_month", "start_season"), teacher.products("START"))
		val (token, order) = newId() to newId()

		// The store has no money yet.
		googleSeason(token, teacher.id, "start_season", order, state = "PENDING")
		val waiting = teacher.buy("start_season", token).expect(200).body!!
		assertEquals(listOf("WAITING", "false"), listOf("status", "started").map { waiting[it].asString() })
		assertEquals("FREE", teacher.shown()[0])
		assertTrue(teacher.receipts().isEmpty())

		googleSeason(token, teacher.id, "start_season", order)
		googleOrder(order, 1189)
		googleNews(mapOf("oneTimeProductNotification" to mapOf("purchaseToken" to token, "sku" to "start_season", "notificationType" to 1))).expect(200)
		assertEquals(listOf<String?>("START", "SEASON", "$seasonEnd"), teacher.shown())
		assertContains(stores.calls.last(), "/purchases/products/start_season/tokens/$token:consume")
		assertEquals("Bearer google-token", stores.tokens.last())
		// Nothing happens twice.
		googleSeason(token, teacher.id, "start_season", order, isConsumed = true)
		assertTrue(teacher.buy("start_season", token).expect(200).body!!["started"].asBoolean())
		val receipt = teacher.receipts().single()
		assertEquals(listOf("1189.99", "EGP", order), listOf("amount", "currency", "orderId").map { receipt[it].asString() })
		val history = api.call("GET", "/api/users/${teacher.id}/plan", token = root).expect(200).body!!["history"].values().single()
		assertEquals("GOOGLE_PLAY", history["store"].asString())
		assertTrue(history["givenBy"].isNull)

		// No smaller one, no month, and the same again only for another season.
		assertEquals(listOf(null, null), teacher.products("START"))
		assertEquals(listOf(null, "plus_season_from_start"), teacher.products("PLUS"))
		teacher.season(seasonEnd.plusDays(1), seasonEnd.plusDays(200))
		assertEquals(listOf(null, "start_season"), teacher.products("START"))
		val (bigger, difference) = newId() to newId()
		googleSeason(bigger, teacher.id, "plus_season_from_start", difference)
		googleOrder(difference, 800)
		teacher.buy("plus_season_from_start", bigger).expect(200)
		assertEquals(listOf<String?>("PLUS", "SEASON", "$seasonEnd"), teacher.shown())
		assertEquals(listOf(null, null), teacher.products("START"))

		// The money of the first goes back, though the second was only the difference.
		googleOrder(order, 1189, state = "REFUNDED")
		googleNews(mapOf("voidedPurchaseNotification" to mapOf("purchaseToken" to token, "orderId" to order, "productType" to 2))).expect(200)
		assertEquals("PLUS", teacher.shown()[0])
		val found = review(teacher).single()
		assertEquals("REFUNDED", found["status"].asString())
		assertFalse(found["payments"][0]["refundedAt"].isNull)
		api.call("PUT", "/api/store-purchases/${found["id"].asString()}/reviewed", token = root).expect(200)
		assertTrue(review(teacher).isEmpty())
	}

	@Test
	fun `a month from Google renews, changes and ends`() {
		val teacher = Teacher()
		val token = newId()
		val first = newId()
		googleMonth(token, teacher.id, "start_month", first, inDays(30))
		googleOrder(first, 149)
		// The app closed before it could tell us.
		monthNews(token).expect(200)
		assertEquals(listOf<String?>("START", "MONTH", day(inDays(30))), teacher.shown())
		assertEquals(listOf("GOOGLE_PLAY", "true"), listOf("store", "renews").map { teacher.plan()[it].asString() })
		assertContains(stores.calls.last(), "/purchases/subscriptions/start_month/tokens/$token:acknowledge")
		// The month has to be cancelled before a season.
		assertEquals(listOf<String?>("plus_month", null), teacher.products("PLUS"))
		Teacher().buy("start_month", token).expect(409, "STORE_PURCHASE_TAKEN")

		val second = newId()
		googleMonth(token, teacher.id, "start_month", second, inDays(60), isAcknowledged = true)
		googleOrder(second, 149)
		repeat(2) { monthNews(token).expect(200) }
		assertEquals(day(inDays(60)), teacher.shown()[2])
		assertEquals(2, teacher.receipts().size)
		assertEquals(1, api.call("GET", "/api/users/${teacher.id}/plan", token = root).expect(200).body!!["history"].size())

		// A bigger plan has another token, and the old one ends.
		val (bigger, third) = newId() to newId()
		googleMonth(token, teacher.id, "start_month", second, Instant.now().minusSeconds(5), state = "EXPIRED", renews = false, isAcknowledged = true)
		googleMonth(bigger, teacher.id, "plus_month", third, inDays(60), replaces = token)
		googleOrder(third, 100)
		teacher.buy("plus_month", bigger).expect(200)
		monthNews(token).expect(200)
		assertEquals(listOf<String?>("PLUS", "MONTH", day(inDays(60))), teacher.shown())

		// Cancelled: it goes on until the end. A season can then be bought.
		googleMonth(bigger, teacher.id, "plus_month", third, inDays(60), state = "CANCELED", renews = false, isAcknowledged = true)
		monthNews(bigger).expect(200)
		assertEquals("false", teacher.plan()["renews"].asString())
		assertEquals("plus_season", teacher.products("PLUS")[1])

		// The notification of the end was lost, so we ask ourselves.
		googleMonth(bigger, teacher.id, "plus_month", third, Instant.now().minus(2, ChronoUnit.DAYS), state = "EXPIRED", renews = false, isAcknowledged = true)
		db.update("update store_purchases set checked_at = timestampadd(day, -3, checked_at), expires_at = timestampadd(day, -70, expires_at) where purchase_key = ?", bigger)
		val id = purchases.findToCheck().single { "$it" == db.queryForObject("select id from store_purchases where purchase_key = ?", String::class.java, bigger) }
		db.update("update teacher_plans set start_date = ? where teacher_id = ? and stopped_at is null", today.minusDays(20), "${teacher.id}")
		purchases.check(id)
		assertEquals("FREE", teacher.shown()[0])
		assertEquals("PLUS", teacher.plan()["ended"]["plan"].asString())
	}

	@Test
	fun `a store that takes a month already paid in cash is looked at by an admin`() {
		val teacher = Teacher()
		val token = newId()
		val (first, second) = newId() to newId()
		googleMonth(token, teacher.id, "start_month", first, inDays(30), isAcknowledged = true)
		googleOrder(first, 149)
		teacher.buy("start_month", token).expect(200)
		// The card failed, so the teacher paid an admin.
		googleMonth(token, teacher.id, "start_month", first, Instant.now().minus(2, ChronoUnit.DAYS), state = "ON_HOLD", isAcknowledged = true)
		db.update("update teacher_plans set start_date = ? where teacher_id = ?", today.minusDays(32), "${teacher.id}")
		monthNews(token).expect(200)
		assertEquals("FREE", teacher.shown()[0])
		api.call("POST", "/api/users/${teacher.id}/plan/renewal", token = root).expect(201)
		val cash = teacher.shown()
		assertTrue(teacher.plan()["store"].isNull)

		// Then the store got its money after all.
		googleMonth(token, teacher.id, "start_month", second, inDays(45), isAcknowledged = true)
		googleOrder(second, 149)
		repeat(2) { monthNews(token).expect(200) }
		assertEquals(cash, teacher.shown())
		assertEquals(1, review(teacher).size)
		assertEquals(listOf(second, null, first), teacher.receipts().map { if (it["orderId"].isNull) null else it["orderId"].asString() })
	}

	@Test
	fun `a month from Apple renews, changes and is refunded`() {
		val teacher = Teacher()
		val (first, second, third) = List(3) { newId() }
		appleMonth(first, first, teacher.id, "plus_month", inDays(30), 249)
		assertEquals("PAID", teacher.buy("plus_month", first, "APP_STORE").expect(200).body!!["status"].asString())
		assertEquals(listOf<String?>("PLUS", "MONTH", day(inDays(30))), teacher.shown())
		assertEquals(3, stores.tokens.last().removePrefix("Bearer ").split('.').size)

		// The teacher chose a smaller one in the App Store, which starts with the next month.
		appleMonth(second, first, teacher.id, "start_month", inDays(60), 149)
		appleNews("DID_RENEW", appleTransaction(second, first, teacher.id, "start_month", inDays(60), 149)).expect(200)
		assertEquals(listOf<String?>("START", "MONTH", day(inDays(60))), teacher.shown())
		assertEquals(listOf("149.0", "249.0"), teacher.receipts().map { it["amount"].asString().removeSuffix("0").let { text -> if (text.endsWith(".")) text + "0" else text } })

		// Apple tries to take the money for some more days.
		appleMonth(second, first, teacher.id, "start_month", Instant.now(), 149, status = 4, grace = inDays(6))
		appleNews("DID_FAIL_TO_RENEW", appleTransaction(second, first, teacher.id, "start_month", Instant.now(), 149)).expect(200)
		assertEquals(day(inDays(6)), teacher.shown()[2])

		appleMonth(third, first, teacher.id, "start_month", inDays(36), 149, status = 5)
		val refunded = appleTransaction(third, first, teacher.id, "start_month", inDays(36), 149, revoked = true)
		stores.answers["api.storekit.apple.com/inApps/v1/transactions/$third"] = mapOf("signedTransactionInfo" to refunded)
		repeat(2) { appleNews("REFUND", refunded).expect(200) }
		assertEquals("FREE", teacher.shown()[0])
		assertFalse(teacher.receipts().single { it["orderId"].asString() == third }["refundedAt"].isNull)
	}

	@Test
	fun `what was paid but does not fit is looked at by an admin`() {
		val teacher = Teacher(season = false)
		assertEquals(listOf<String?>("start_month", null), teacher.products("START"))
		val (token, order) = newId() to newId()
		googleSeason(token, teacher.id, "start_season", order)
		googleOrder(order, 1189)
		val answer = teacher.buy("start_season", token).expect(200).body!!
		assertEquals(listOf("PAID", "false", "true"), listOf("status", "started", "needsReview").map { answer[it].asString() })
		// Not consumed, so that Google gives the money back if nobody helps.
		assertFalse(stores.calls.any { it.endsWith(":consume") })
		assertEquals(1, review(teacher).size)
		// The teacher adds the season and tries again.
		teacher.season(today, seasonEnd)
		assertTrue(teacher.buy("start_season", token).expect(200).body!!["started"].asBoolean())
		assertTrue(review(teacher).isEmpty())

		// The cheap way to a big plan, without the plan it needs.
		val other = Teacher()
		val cheap = newId()
		googleSeason(cheap, other.id, "max_season_from_pro", newId())
		assertFalse(other.buy("max_season_from_pro", cheap).expect(200).body!!["started"].asBoolean())
		assertEquals("FREE", other.shown()[0])
	}

	@Test
	fun `a purchase counts once, for one teacher, and only when the store says so`() {
		val (teacher, other) = Teacher() to Teacher()
		teacher.buy("start_month", newId()).expect(404, "STORE_PURCHASE_NOT_FOUND")
		teacher.buy("gold", newId()).expect(400, "VALIDATION_FAILED")
		val (token, order) = newId() to newId()
		googleSeason(token, teacher.id, "start_season", order)
		googleOrder(order, 1189)
		other.buy("start_season", token).expect(409, "STORE_PURCHASE_TAKEN")
		// The app and Google tell us at the same time.
		val pool = Executors.newFixedThreadPool(4)
		try {
			val news = mapOf("oneTimeProductNotification" to mapOf("purchaseToken" to token, "sku" to "start_season", "notificationType" to 1))
			val address = address("GOOGLE_PLAY")
			pool.invokeAll(List(4) { Callable { if (it % 2 == 0) teacher.buy("start_season", token) else googleNews(news, address) } }).forEach { it.get().expect(200) }
		} finally {
			pool.shutdown()
		}
		assertEquals(1, teacher.receipts().size)
		assertEquals(1, api.call("GET", "/api/users/${teacher.id}/plan", token = root).expect(200).body!!["history"].size())
		assertEquals("FREE", other.shown()[0])

		val app = newId()
		stores.answers["api.storekit.apple.com/inApps/v1/transactions/$app"] = mapOf("signedTransactionInfo" to appleTransaction(app, app, other.id, "max_season", null, 6390, bundle = "com.other.app"))
		other.buy("max_season", app, "APP_STORE").expect(503, "STORE_UNAVAILABLE")

		googleNews(mapOf("testNotification" to mapOf("version" to "1.0"))).expect(200)
		googleNews(mapOf("version" to "1.0"), "/api/store-notifications/GOOGLE_PLAY/wrong").expect(400, "INVALID_STORE_NOTIFICATION")
		api.call("POST", address("APP_STORE"), mapOf("signedPayload" to "nothing")).expect(400, "INVALID_STORE_NOTIFICATION")
		stores.isDown = true
		// The store sends it again later.
		monthNews(token).expect(503, "STORE_UNAVAILABLE")
		assertNotNull(db.queryForObject("select last_error from store_accounts where type = 'GOOGLE_PLAY'", String::class.java))
	}

	@Test
	fun `purchases without real money only count when an admin allows them`() {
		val teacher = Teacher()
		val (id, token) = newId() to newId()
		appleMonth(id, id, teacher.id, "start_month", inDays(1), 149, host = "api.storekit-sandbox.apple.com")
		googleMonth(token, teacher.id, "plus_month", null, inDays(1), isTest = true)
		teacher.buy("start_month", id, "APP_STORE").expect(409, "STORE_TEST_PURCHASE")
		teacher.buy("plus_month", token).expect(409, "STORE_TEST_PURCHASE")
		monthNews(token).expect(200)
		assertEquals("FREE", teacher.shown()[0])
		api.call("PATCH", "/api/stores/APP_STORE", mapOf("allowsTests" to true), root).expect(200)
		teacher.buy("start_month", id, "APP_STORE").expect(200)
		assertEquals("START", teacher.shown()[0])
		assertTrue(api.call("GET", "/api/store-purchases?store=APP_STORE&teacherId=${teacher.id}", token = root).expect(200).body!!["items"][0]["isTest"].asBoolean())
	}

	@Test
	fun `the keys of a store are checked and never shown`() {
		val all = api.call("GET", "/api/stores", token = root).expect(200)
		assertEquals(StoreProduct.ALL.map { it.id }.toSet(), all.body!!["products"].values().map { it["id"].asString() }.toSet())
		assertEquals(14, StoreProduct.ALL.size)
		assertEquals(800, all.body!!["products"].values().single { it["id"].asString() == "plus_season_from_start" }["price"].asInt())
		assertFalse("PRIVATE KEY" in "${all.body}" || "private_key" in "${all.body}")
		val stored = db.queryForObject("select secrets from store_accounts where type = 'APP_STORE'", String::class.java)!!
		assertFalse("PRIVATE" in stored)
		set("APP_STORE", mapOf("privateKey" to "-----BEGIN PRIVATE KEY-----\nabcd\n-----END PRIVATE KEY-----")).expect(400, "VALIDATION_FAILED")
		set("GOOGLE_PLAY", mapOf("serviceAccount" to "{}")).expect(400, "VALIDATION_FAILED")
		assertEquals(stored, db.queryForObject("select secrets from store_accounts where type = 'APP_STORE'", String::class.java))
		db.update("update store_accounts set active = false")
		val teacher = Teacher()
		teacher.buy("start_month", "x").expect(503, "STORE_UNAVAILABLE")
		assertEquals(0, teacher.call("GET", "plan/stores").expect(200).body!!["stores"].size())
		db.update("update store_accounts set settings = '{}', secrets = ''")
		api.call("PUT", "/api/stores/APP_STORE/status", mapOf("active" to true), root).expect(409, "STORE_NOT_READY")
		assertNull(teacher.shown()[1])
	}

	private companion object {
		private fun pem(key: ByteArray) = "-----BEGIN PRIVATE KEY-----\n${Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(key)}\n-----END PRIVATE KEY-----\n"
		/** Made for each run, and known to no store. */
		val APPLE_KEY = pem(KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair().private.encoded)
		val GOOGLE_KEY = pem(KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair().private.encoded)
			.let { """{"type": "service_account", "client_email": "test@elmistr.test", "private_key": "${it.replace("\n", "\\n")}"}""" }
	}
}
