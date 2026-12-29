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
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FakeSenderConfig::class)
class AuditTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: org.springframework.jdbc.core.JdbcTemplate

	private val api by lazy { ApiClient(mvc, json) }

	private fun signIn(role: String): Pair<Long, String> {
		val email = Unique.email()
		val id = api.createUser(role, email).expect(201).userId
		return id to api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
	}

	/** The ids of who added it and who last changed it. */
	private fun people(kind: String, id: Long, token: String): Pair<Long?, Long?> {
		val body = api.call("GET", "/api/audit/$kind/$id", token = token).expect(200).body!!
		return listOf("createdBy", "updatedBy").map { body[it].takeUnless { person -> person.isNull }?.get("id")?.asLong() }.let { it[0] to it[1] }
	}

	@Test
	fun `records who added and who last changed something`() {
		val (first, firstToken) = signIn("ADMIN")
		val (second, secondToken) = signIn("ADMIN")
		val centerId = api.createCenter("Audited", firstToken)
		assertEquals(first to first, people("CENTER", centerId, firstToken))
		api.call("PATCH", "/api/centers/$centerId", mapOf("name" to "Audited 2"), secondToken).expect(200)
		assertEquals(first to second, people("CENTER", centerId, firstToken))
		val body = api.call("GET", "/api/audit/CENTER/$centerId", token = firstToken).body!!
		assertTrue(body["updatedAt"].asString() > body["createdAt"].asString())
		assertEquals("Test User", body["updatedBy"]["fullName"].asString())
		// A change that is refused is not recorded.
		api.call("PATCH", "/api/centers/$centerId", mapOf("name" to " "), firstToken).expect(400)
		assertEquals(first to second, people("CENTER", centerId, firstToken))

		val grade = mapOf("code" to "AUDITED", "nameEn" to "Audited", "nameAr" to "اختبار", "sortOrder" to 990)
		val gradeId = api.call("POST", "/api/grades", grade, secondToken).expect(201).body!!["id"].asLong()
		assertEquals(second to second, people("GRADE", gradeId, firstToken))
		api.call("DELETE", "/api/grades/$gradeId", token = firstToken).expect(204)
		api.call("GET", "/api/audit/GRADE/$gradeId", token = firstToken).expect(404, "GRADE_NOT_FOUND")
	}

	@Test
	fun `changes that only touch lists are recorded too`() {
		val root = api.root()
		val rootId = api.call("GET", "/api/me", token = root).body!!["id"].asLong()
		val (adminId, admin) = signIn("ADMIN")
		val (teacherId, teacher) = signIn("TEACHER")
		val (userId, user) = signIn("USER")
		val centerId = api.createCenter("Audited Lists", root)
		assertEquals(rootId to rootId, people("USER", userId, root))

		api.call("PUT", "/api/users/$userId/teachers/$teacherId", token = admin).expect(204)
		assertEquals(rootId to adminId, people("USER", userId, root))
		api.call("PUT", "/api/users/$userId/centers/$centerId", token = root).expect(204)
		assertEquals(rootId to rootId, people("USER", userId, root))
		// Adding the same one again changes nothing.
		api.call("PUT", "/api/users/$userId/centers/$centerId", token = admin).expect(204)
		assertEquals(rootId to rootId, people("USER", userId, root))
		api.call("DELETE", "/api/users/$userId/teachers/$teacherId", token = admin).expect(204)
		assertEquals(rootId to adminId, people("USER", userId, root))

		val child = mapOf("firstName" to "Omar", "lastName" to "Hassan", "grade" to "PREP_3", "schoolType" to "LANGUAGES")
		val childId = api.call("POST", "/api/me/children", child, user).expect(201).body!!["id"].asLong()
		assertEquals(userId to userId, people("CHILD", childId, root))
		api.call("PUT", "/api/children/$childId/teachers/$teacherId", token = admin).expect(204)
		assertEquals(userId to adminId, people("CHILD", childId, root))

		api.call("PATCH", "/api/me/teacher/profile", mapOf("grades" to listOf("PREP_1")), teacher).expect(200)
		assertEquals(rootId to teacherId, people("USER", teacherId, root))
		api.call("PUT", "/api/centers/$centerId/teachers/$teacherId", token = admin).expect(204)
		assertEquals(rootId to adminId, people("USER", teacherId, root))

		val role = api.call("GET", "/api/roles", token = root).body!!.values().single { it["name"].asString() == "USER" }
		api.call("PUT", "/api/roles/USER/permissions", mapOf("permissions" to role["permissions"].values().map { it.asString() }), root).expect(200)
		assertEquals(null to rootId, people("ROLE", role["id"].asLong(), root))

		for (token in listOf(user, teacher)) api.call("GET", "/api/audit/USER/$userId", token = token).expect(403)
		api.call("GET", "/api/audit/USER/999999", token = admin).expect(404, "USER_NOT_FOUND")
	}

	@Test
	fun `a change by someone who is not signed in is not blamed on whoever changed it before`() {
		val (id) = signIn("USER")
		val email = db.queryForObject("select email from users where id = ?", String::class.java, id)
		db.update("update users set updated_at = '2020-01-01 00:00:00' where id = ?", id)
		// Signing in is not a change.
		api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200)
		assertEquals(2020, db.queryForObject("select year(updated_at) from users where id = ?", Int::class.java, id))
		val initializer = org.springframework.transaction.support.TransactionTemplate(transactions)
		initializer.executeWithoutResult { users.findById(id).get().about = "Changed by the system" }
		val root = api.root()
		assertEquals(null, people("USER", id, root).second)
	}

	@Autowired lateinit var transactions: org.springframework.transaction.PlatformTransactionManager
	@Autowired lateinit var users: com.elmistr.backend.repositories.UserRepository
}
