package com.elmistr.backend

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import com.elmistr.backend.config.TestDataInitializer
import org.springframework.boot.DefaultApplicationArguments
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Has its own database, so its users do not appear in other tests. */
@SpringBootTest(properties = ["app.test-data.password=test-data-pass-1", "spring.datasource.url=jdbc:h2:mem:testdata;MODE=MySQL;DB_CLOSE_DELAY=-1"])
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TestDataTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var testData: TestDataInitializer
	private val api by lazy { ApiClient(mvc, json) }

	@Test
	fun `creates the test data once and shows it to admins`() {
		testData.run(DefaultApplicationArguments())
		val root = api.root()
		fun get(path: String, token: String = root) = api.call("GET", path, token = token)
		fun total(path: String) = get(path).expect(200).body!!["totalItems"].asInt()
		assertEquals(27, total("/api/users?role=TEACHER"))
		assertEquals(2, total("/api/users?awaitingReview=true"))
		assertEquals(12, total("/api/users?role=USER"))

		assertEquals(14, total("/api/children"))
		val nadia = api.call("POST", "/api/auth/login", mapOf("identifier" to "parent1@example.com", "password" to "test-data-pass-1")).expect(200).access
		val ziad = get("/api/me/children", nadia).expect(200).body!!["items"].values().first { it["firstName"].asString() == "Ziad" }["id"].uuid()
		val nearby = get("/api/teachers?lat=30.0626&lng=31.3379&childId=$ziad", nadia).expect(200).body!!["items"].values().map { it["fullName"].asString() }
		assertTrue(nearby.containsAll(listOf("Hala Mostafa", "Nour Samir")), "$nearby")
		assertEquals(2, total("/api/children?search=hassan"))
		val found = get("/api/children?grade=SEC_3&sort=name").expect(200).body!!["items"]
		assertEquals(listOf("Adam"), found.values().map { it["firstName"].asString() })
		val child = get("/api/children/${found[0]["id"].uuid()}").expect(200).body!!
		assertEquals(found[0], child)
		assertEquals("Mervat Selim", child["user"]["fullName"].asString())
		assertEquals("GUARDIAN" to false, child["user"]["relation"].asString() to child["user"]["invited"].asBoolean())
		assertEquals(true, get("/api/children?search=yed").expect(200).body!!["items"][0]["user"]["invited"].asBoolean())
		assertEquals(2 to 1, get("/api/children/${child["id"].uuid()}/memberships").expect(200).body!!.let { it["teachers"].size() to it["centers"].size() })
		val nile = get("/api/centers?search=nile").expect(200).body!!["items"][0]
		assertEquals(listOf(2, 3), listOf(nile["media"].size(), nile["studentCount"].asInt()))
		fun teacher(number: Int) = get("/api/users?search=teacher$number@example.com").expect(200).body!!["items"][0]["id"].uuid()
		fun seasons(number: Int) = get("/api/users/${teacher(number)}/seasons").expect(200).body!!.values()
			.map { listOf(it["status"].asString(), it["groupCount"].asInt(), it["studentCount"].asInt()) }
		assertEquals(listOf(listOf("OPEN", 1, 0), listOf("OPEN", 6, 6), listOf("SAVED", 1, 1)), seasons(1))
		assertEquals(listOf(listOf("OPEN", 3, 2)), seasons(2))
		// Also the season of the center, with the group they teach there.
		assertEquals(listOf(listOf("OPEN", 3, 2), listOf("OPEN", 1, 2)), seasons(3))
		assertEquals(listOf(listOf("OPEN", 0, 0), listOf("OPEN", 1, 1), listOf("OPEN", 1, 1), listOf("OPEN", 3, 2)), seasons(9))
		val hala = teacher(1)
		val current = get("/api/users/$hala/seasons").body!!.values().first { it["center"].isNull }["id"].uuid()
		val slots = get("/api/users/$hala/seasons/$current").expect(200).body!!["groups"].values().associate { it["name"].asString() to it["slots"].size() }
		assertEquals(listOf(14, 4, 8), listOf("Prep 3 Intensive", "Prep 1 A", "Prep 2 Exam revision").map { slots[it] })

		val desk = api.call("POST", "/api/auth/login", mapOf("identifier" to "center1@example.com", "password" to "test-data-pass-1")).expect(200).access
		// Its own three, and four who only come for a group.
		assertEquals(7, get("/api/me/students", desk).expect(200).body!!["totalItems"].asInt())
		val own = get("/api/me/center", desk).expect(200).body!!
		assertEquals("Nile Learning Center" to 7, own["name"].asString() to own["studentCount"].asInt())
		assertEquals(2, total("/api/users?role=CENTER"))
		val second = api.call("POST", "/api/auth/login", mapOf("identifier" to "center2@example.com", "password" to "test-data-pass-1")).expect(200).access
		assertEquals("سنتر النور", get("/api/me/center", second).expect(200).body!!["name"].asString())
		assertEquals(3, get("/api/me/students", second).expect(200).body!!["totalItems"].asInt())
		fun free(path: String) = get(path).expect(200).body!!.values().count { it["group"].isNull }
		assertEquals(2, free("/api/users/$hala/seasons/$current/slots"))
		for ((center, count) in listOf("Nile" to 4, "النور" to 4)) {
			val id = get("/api/centers?search=$center").expect(200).body!!["items"][0]["id"].uuid()
			assertEquals(count, free("/api/centers/$id/seasons/${get("/api/centers/$id/seasons").expect(200).body!![0]["id"].uuid()}/slots"))
		}
		assertEquals(listOf(8, 2, 1), listOf("", "?status=WAITING", "?status=DECLINED").map { total("/api/bookings$it") })
		assertEquals(listOf(3, 1), listOf("PAID", "LATE").map { total("/api/payments?status=$it") })
		assertEquals(1, total("/api/refunds?status=TO_REFUND"))
		assertEquals(listOf(3, 10, 8, 6), listOf("ACTIVE", "ENDED", "EXPIRED", "FREE").map { total("/api/subscriptions?state=$it") })
		val renewals = (10..19).map { get("/api/users/${teacher(it)}/plan").expect(200).body!!["renewal"] }
		assertEquals(listOf("START MONTH", "PLUS MONTH", "START SEASON", "PLUS SEASON", "PRO MONTH", "PRO SEASON", "MAX MONTH", "MAX SEASON", "PRO MONTH", "START MONTH"), renewals.map { "${it["plan"].asString()} ${it["period"].asString()}" })
		// Those have no season to renew for.
		assertEquals(listOf(12, 17), (10..19).filter { renewals[it - 10]["endDate"].isNull })
		assertEquals(3, get("/api/users/${teacher(18)}/plan").expect(200).body!!["history"].size())
		assertEquals(listOf(2, 1), listOf("", "?needsReview=true").map { total("/api/store-purchases$it") })
		assertEquals(listOf(2, 1), listOf("CHECKING", "REJECTED").map { total("/api/payout-accounts?status=$it") })
		get("/api/children/$UNKNOWN").expect(404, "CHILD_NOT_FOUND")
		get("/api/children?sort=userId").expect(400, "INVALID_SORT")

		val parent = api.call("POST", "/api/auth/login", mapOf("identifier" to "parent3@example.com", "password" to "test-data-pass-1")).expect(200)
		get("/api/children", parent.access).expect(403)
		get("/api/children/${child["id"].uuid()}", parent.access).expect(403)
	}
}
