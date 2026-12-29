package com.elmistr.backend

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FakeSenderConfig::class)
class GradeTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper

	private val api by lazy { ApiClient(mvc, json) }

	private fun signIn(role: String): String {
		val email = Unique.email()
		api.createUser(role, email).expect(201)
		return api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
	}
	private fun grade(code: String, order: Int = 35) = mapOf("code" to code, "nameEn" to " Primary 3 ", "nameAr" to "٣ ابتدائي", "sortOrder" to order)
	private fun options(token: String, language: String = "en") =
		api.call("GET", "/api/grades/options", token = token, language = language).expect(200).body!!.values()

	@Test
	fun `an admin adds, changes and deletes a grade`() {
		val admin = signIn("ADMIN")
		val first = api.call("GET", "/api/grades?size=2", token = admin).expect(200).body!!
		assertEquals(listOf("PRIMARY_4", "PRIMARY_5"), first["items"].values().map { it["code"].asString() })
		assertEquals("٤ ابتدائي", first["items"][0]["nameAr"].asString())

		val created = api.call("POST", "/api/grades", grade("PRIMARY_3"), admin).expect(201).body!!
		assertEquals("Primary 3", created["nameEn"].asString())
		assertTrue(created["active"].asBoolean())
		val path = "/api/grades/${created["id"].uuid()}"
		api.call("POST", "/api/grades", grade("PRIMARY_3"), admin).expect(409, "GRADE_CODE_IN_USE")
		for (bad in listOf(grade("primary 3"), grade(""), grade("X", -1), grade("X") + ("nameAr" to " "), grade("X") - "nameEn")) {
			api.call("POST", "/api/grades", bad, admin).expect(400, "VALIDATION_FAILED")
		}

		assertEquals("PRIMARY_3", options(admin).first()["code"].asString())
		// Higher than any grade other tests leave behind.
		api.call("PATCH", path, mapOf("nameEn" to "Third", "sortOrder" to 5000), admin).expect(200)
		val changed = api.call("GET", path, token = admin).expect(200).body!!
		assertEquals(listOf("PRIMARY_3", "Third", "٣ ابتدائي"), listOf("code", "nameEn", "nameAr").map { changed[it].asString() })
		assertEquals("Third", options(admin).last()["name"].asString())
		assertEquals("٣ ابتدائي", options(admin, "ar").last()["name"].asString())

		api.call("DELETE", path, token = admin).expect(200)
		api.call("GET", path, token = admin).expect(404, "GRADE_NOT_FOUND")
	}

	@Test
	fun `filters and sorts grades`() {
		val root = api.root()
		fun codes(query: String) = api.call("GET", "/api/grades?$query", token = root).expect(200).body!!["items"].values().map { it["code"].asString() }
		assertEquals(listOf("PREP_3", "PREP_2", "PREP_1"), codes("search=prep&sort=code,desc"))
		assertEquals(listOf("SEC_1", "SEC_2", "SEC_3"), codes("search=ثانوي"))
		assertEquals(listOf("PREP_1", "PREP_2"), codes("search=prep&sort=nameEn&size=2&active=true"))
		assertTrue(codes("search=prep&active=false").isEmpty())
		val wrong = api.call("GET", "/api/grades?active=maybe", token = root).expect(400, "VALIDATION_FAILED").body!!
		assertEquals("is missing or not valid", wrong["errors"]["active"].asString())
		api.call("GET", "/api/grades?sort=id;drop", token = root).expect(400, "INVALID_SORT")
	}

	@Test
	fun `a grade in use can be turned off but not deleted`() {
		val root = api.root()
		val parent = signIn("USER")
		val path = "/api/grades/${api.call("POST", "/api/grades", grade("IN_USE"), root).expect(201).body!!["id"].uuid()}"
		val child = mapOf("firstName" to "Omar", "lastName" to "Hassan", "grade" to "IN_USE", "schoolType" to "ARABIC")
		val childPath = "/api/me/children/${api.call("POST", "/api/me/children", child, parent).expect(201).body!!["id"].uuid()}"

		api.call("DELETE", path, token = root).expect(409, "GRADE_IN_USE")
		api.call("PATCH", path, mapOf("active" to false), root).expect(200)
		assertFalse(options(parent).single { it["code"].asString() == "IN_USE" }["active"].asBoolean())
		api.call("POST", "/api/me/children", child, parent).expect(400, "INVALID_GRADE")
		// Omar keeps the grade, and the rest of his details can still change.
		api.call("PATCH", childPath, mapOf("grade" to "IN_USE", "firstName" to "Omar Ali"), parent).expect(200)
		api.call("PATCH", childPath, mapOf("grade" to "PREP_1"), parent).expect(200)
		api.call("PATCH", childPath, mapOf("grade" to "IN_USE"), parent).expect(400, "INVALID_GRADE")
		api.call("DELETE", path, token = root).expect(200)
	}

	@Test
	fun `subjects are managed the same way and listed before signing in`() {
		val admin = signIn("ADMIN")
		val subject = mapOf("code" to "GERMAN", "nameEn" to "German", "nameAr" to "لغة ألمانية", "sortOrder" to 85)
		val path = "/api/subjects/${api.call("POST", "/api/subjects", subject, admin).expect(201).body!!["id"].uuid()}"
		api.call("POST", "/api/subjects", subject, admin).expect(409, "SUBJECT_CODE_IN_USE")
		val public = api.call("GET", "/api/subjects/options", language = "ar").expect(200).body!!.values().toList()
		assertEquals(listOf("FRENCH", "GERMAN", "OTHER"), public.map { it["code"].asString() }.takeLast(3))
		assertEquals("لغة ألمانية", public[public.size - 2]["name"].asString())

		val teacher = signIn("TEACHER")
		fun teach(vararg codes: String) = api.call("PUT", "/api/me/subjects", mapOf("subjects" to codes.toList()), teacher)
		teach("GERMAN", "MATH").expect(200)
		teach("KLINGON").expect(400, "INVALID_SUBJECT")
		api.call("DELETE", path, token = admin).expect(409, "SUBJECT_IN_USE")
		api.call("PATCH", path, mapOf("active" to false), admin).expect(200)
		teach("GERMAN").expect(200) // Kept, although it is off.
		teach("MATH").expect(200)
		teach("GERMAN").expect(400, "INVALID_SUBJECT")
		for (method in listOf("GET", "PATCH", "DELETE")) api.call(method, path, mapOf("active" to true).takeIf { method == "PATCH" }, teacher).expect(403)
		api.call("GET", "/api/subjects", token = teacher).expect(403)
		api.call("POST", "/api/subjects", subject, teacher).expect(403)
		api.call("DELETE", path, token = admin).expect(200)
		api.call("GET", path, token = admin).expect(404, "SUBJECT_NOT_FOUND")
	}

	@Test
	fun `only admins manage grades and signed-in people list them`() {
		for (token in listOf(signIn("USER"), signIn("TEACHER"))) {
			assertTrue(options(token).size >= 9)
			api.call("GET", "/api/grades", token = token).expect(403)
			api.call("GET", "/api/grades/$UNKNOWN", token = token).expect(403)
			api.call("POST", "/api/grades", grade("NOPE"), token).expect(403)
			api.call("PATCH", "/api/grades/$UNKNOWN", mapOf("active" to false), token).expect(403)
			api.call("DELETE", "/api/grades/$UNKNOWN", token = token).expect(403)
		}
		api.call("GET", "/api/grades/options").expect(401)
	}
}
