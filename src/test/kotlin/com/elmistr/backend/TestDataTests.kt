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
		assertEquals(9, total("/api/users?role=TEACHER"))
		assertEquals(2, total("/api/users?awaitingReview=true"))
		assertEquals(6, total("/api/users?role=USER"))

		assertEquals(8, total("/api/children"))
		assertEquals(2, total("/api/children?search=hassan"))
		val found = get("/api/children?grade=SEC_3&sort=name").expect(200).body!!["items"]
		assertEquals(listOf("Adam"), found.values().map { it["firstName"].asString() })
		val child = get("/api/children/${found[0]["id"].asLong()}").expect(200).body!!
		assertEquals(found[0], child)
		assertEquals("Mervat Selim", child["user"]["fullName"].asString())
		assertEquals("GUARDIAN", child["user"]["relation"].asString())
		assertEquals(2 to 1, get("/api/children/${child["id"].asLong()}/memberships").expect(200).body!!.let { it["teachers"].size() to it["centers"].size() })
		val nile = get("/api/centers?search=nile").expect(200).body!!["items"][0]
		assertEquals(listOf(2, 3), listOf(nile["media"].size(), nile["studentCount"].asInt()))
		val desk = api.call("POST", "/api/auth/login", mapOf("identifier" to "center1@example.com", "password" to "test-data-pass-1")).expect(200).access
		assertEquals(3, get("/api/me/students", desk).expect(200).body!!["totalItems"].asInt())
		assertEquals("Nile Learning Center", get("/api/me/center", desk).expect(200).body!!["name"].asString())
		assertEquals(2, total("/api/users?role=CENTER"))
		val second = api.call("POST", "/api/auth/login", mapOf("identifier" to "center2@example.com", "password" to "test-data-pass-1")).expect(200).access
		assertEquals("سنتر النور", get("/api/me/center", second).expect(200).body!!["name"].asString())
		assertEquals(2, get("/api/me/students", second).expect(200).body!!["totalItems"].asInt())
		get("/api/children/999999").expect(404, "CHILD_NOT_FOUND")
		get("/api/children?sort=userId").expect(400, "INVALID_SORT")

		val parent = api.call("POST", "/api/auth/login", mapOf("identifier" to "parent3@example.com", "password" to "test-data-pass-1")).expect(200)
		get("/api/children", parent.access).expect(403)
		get("/api/children/${child["id"].asLong()}", parent.access).expect(403)
	}
}
