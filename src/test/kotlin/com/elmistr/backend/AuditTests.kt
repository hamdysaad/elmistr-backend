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
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FakeSenderConfig::class)
class AuditTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: org.springframework.jdbc.core.JdbcTemplate

	private val api by lazy { ApiClient(mvc, json) }

	private fun signIn(role: String): Pair<UUID, String> {
		val email = Unique.email()
		val id = api.createUser(role, email).expect(201).userId
		return id to api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
	}

	/** The ids of who added it and who last changed it. */
	private fun people(kind: String, id: UUID, token: String): Pair<UUID?, UUID?> {
		val body = api.call("GET", "/api/audit/$kind/$id", token = token).expect(200).body!!
		return listOf("createdBy", "updatedBy").map { body[it].takeUnless { person -> person.isNull }?.get("id")?.uuid() }.let { it[0] to it[1] }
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
		val gradeId = api.call("POST", "/api/grades", grade, secondToken).expect(201).body!!["id"].uuid()
		assertEquals(second to second, people("GRADE", gradeId, firstToken))
		api.call("DELETE", "/api/grades/$gradeId", token = firstToken).expect(200)
		api.call("GET", "/api/audit/GRADE/$gradeId", token = firstToken).expect(404, "GRADE_NOT_FOUND")
	}

	@Test
	fun `changes that only touch lists are recorded too`() {
		val root = api.root()
		val rootId = api.call("GET", "/api/me", token = root).body!!["id"].uuid()
		val (adminId, admin) = signIn("ADMIN")
		val (teacherId, teacher) = signIn("TEACHER")
		val (userId, user) = signIn("USER")
		val centerId = api.createCenter("Audited Lists", root)
		assertEquals(rootId to rootId, people("USER", userId, root))

		api.call("PUT", "/api/users/$userId/teachers/$teacherId", token = admin).expect(200)
		assertEquals(rootId to adminId, people("USER", userId, root))
		api.call("PUT", "/api/users/$userId/centers/$centerId", token = root).expect(200)
		assertEquals(rootId to rootId, people("USER", userId, root))
		// Adding the same one again changes nothing.
		api.call("PUT", "/api/users/$userId/centers/$centerId", token = admin).expect(200)
		assertEquals(rootId to rootId, people("USER", userId, root))
		api.call("DELETE", "/api/users/$userId/teachers/$teacherId", token = admin).expect(200)
		assertEquals(rootId to adminId, people("USER", userId, root))

		val child = mapOf("firstName" to "Omar", "lastName" to "Hassan", "grade" to "PREP_3", "schoolType" to "LANGUAGES")
		val childId = api.call("POST", "/api/me/children", child, user).expect(201).body!!["id"].uuid()
		assertEquals(userId to userId, people("CHILD", childId, root))
		api.call("PUT", "/api/children/$childId/teachers/$teacherId", token = admin).expect(200)
		assertEquals(userId to adminId, people("CHILD", childId, root))

		api.call("PATCH", "/api/me/teacher/profile", mapOf("grades" to listOf("PREP_1")), teacher).expect(200)
		assertEquals(rootId to teacherId, people("USER", teacherId, root))
		api.call("PUT", "/api/centers/$centerId/teachers/$teacherId", token = admin).expect(200)
		assertEquals(rootId to adminId, people("USER", teacherId, root))

		val role = api.call("GET", "/api/roles", token = root).body!!.values().single { it["name"].asString() == "USER" }
		api.call("PUT", "/api/roles/USER/permissions", mapOf("permissions" to role["permissions"].values().map { it.asString() }), root).expect(200)
		assertEquals(null to rootId, people("ROLE", role["id"].uuid(), root))

		for (token in listOf(user, teacher)) api.call("GET", "/api/audit/USER/$userId", token = token).expect(403)
		api.call("GET", "/api/audit/USER/$UNKNOWN", token = admin).expect(404, "USER_NOT_FOUND")
	}

	@Test
	fun `a change by someone who is not signed in is not blamed on whoever changed it before`() {
		val (id) = signIn("USER")
		val email = db.queryForObject("select email from users where id = ?", String::class.java, "$id")
		db.update("update users set updated_at = '2020-01-01 00:00:00' where id = ?", "$id")
		// Signing in is not a change.
		api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200)
		assertEquals(2020, db.queryForObject("select year(updated_at) from users where id = ?", Int::class.java, "$id"))
		val initializer = org.springframework.transaction.support.TransactionTemplate(transactions)
		initializer.executeWithoutResult { users.findById(id).get().about = "Changed by the system" }
		val root = api.root()
		assertEquals(null, people("USER", id, root).second)
	}

	private fun log(kind: String, id: UUID, token: String = api.root()) =
		api.call("GET", "/api/audit/$kind/$id/log", token = token).expect(200).body!!["items"].values().toList()

	/** Such as "status: ACTIVE > SUSPENDED" and "teachers: +Test User". */
	private fun tools.jackson.databind.JsonNode.texts(): List<String> = this["changes"].values().map { change ->
		val field = change["field"].asString()
		val lists = change["added"].values().map { "+${it.asString()}" } + change["removed"].values().map { "-${it.asString()}" }
		if (lists.isNotEmpty()) "$field: ${lists.joinToString()}"
		else "$field: ${listOf("from", "to").joinToString(" > ") { if (change[it].isNull) "" else change[it].asString() }}"
	}

	@Test
	fun `the log of a user has every change with its values, but never a password`() {
		val root = api.root()
		val (adminId, admin) = signIn("ADMIN")
		val (userId, user) = signIn("USER")
		assertEquals(listOf("CREATED"), log("USER", userId).map { it["action"].asString() })
		api.call("PATCH", "/api/users/$userId", mapOf("firstName" to "Nadia"), admin).expect(200)
		// Saving the same again changes nothing.
		api.call("PATCH", "/api/users/$userId", mapOf("firstName" to "Nadia"), admin).expect(200)
		api.call("PUT", "/api/me/password", mapOf("currentPassword" to ApiClient.PASSWORD, "newPassword" to "other-password-2"), user).expect(200)
		api.call("PUT", "/api/users/$userId/roles", mapOf("roles" to listOf("USER", "TEACHER")), root).expect(200)
		api.call("PUT", "/api/users/$userId/status", mapOf("status" to "SUSPENDED"), admin).expect(200)
		// A change that is refused is not in the log.
		api.call("PATCH", "/api/users/$userId", mapOf("firstName" to "Mona", "email" to "root@test.local"), admin).expect(409)

		val entries = log("USER", userId)
		assertEquals(
			listOf(listOf("status: ACTIVE > SUSPENDED"), listOf("roles: +TEACHER"), listOf("password:  > "), listOf("firstName: Test > Nadia"), emptyList()),
			entries.map { it.texts() },
		)
		assertEquals(adminId, entries[0]["by"]["id"].uuid())
		assertEquals(userId, entries[2]["by"]["id"].uuid())
		val stored = db.queryForList("select changes from audit_log where kind = 'USER' and record_id = ?", String::class.java, "$userId").joinToString()
		assertTrue("$2" !in stored && "bcrypt" !in stored, stored)

		assertEquals(2, api.call("GET", "/api/audit/USER/$userId/log?page=1&size=3", token = admin).expect(200).body!!["items"].size())
		api.call("GET", "/api/audit/USER/$userId/log", token = signIn("USER").second).expect(403)
		api.call("GET", "/api/audit/USER/$UNKNOWN/log", token = admin).expect(404, "USER_NOT_FOUND")
	}

	@Test
	fun `the log of a child and a center shows who joined and left, also after they are deleted`() {
		val root = api.root()
		val (teacherId) = signIn("TEACHER")
		val (userId, user) = signIn("USER")
		val centerId = api.createCenter("Logged", root)
		val child = mapOf("firstName" to "Omar", "lastName" to "Hassan", "grade" to "PREP_3", "schoolType" to "LANGUAGES")
		val childId = api.call("POST", "/api/me/children", child, user).expect(201).body!!["id"].uuid()
		api.call("PATCH", "/api/me/children/$childId", mapOf("grade" to "SEC_1", "school" to "Nile"), user).expect(200)
		api.call("PUT", "/api/children/$childId/centers/$centerId", token = root).expect(200)
		api.call("PUT", "/api/children/$childId/teachers/$teacherId", token = root).expect(200)
		assertEquals(
			listOf(listOf("teachers: +Test User"), listOf("studyCenters: +Logged"), listOf("grade: PREP_3 > SEC_1", "school:  > Nile"), emptyList()),
			log("CHILD", childId).map { it.texts() },
		)
		api.call("DELETE", "/api/me/children/$childId", token = user).expect(200)
		assertEquals("DELETED", log("CHILD", childId).first()["action"].asString())
		assertEquals(listOf("children: -Omar Hassan"), log("USER", userId).first().texts())
		assertEquals(listOf("students: -Omar Hassan"), log("USER", teacherId).first().texts())

		api.call("PUT", "/api/centers/$centerId/teachers/$teacherId", token = root).expect(200)
		assertEquals(listOf("teachingPlaces: +CENTER", "centers: +Logged").sorted(), log("USER", teacherId).first().texts().sorted())
		api.call("DELETE", "/api/centers/$centerId/teachers/$teacherId", token = root).expect(200)
		api.createCenterAccount(centerId, Unique.email(), root).expect(201)
		api.call("PUT", "/api/centers/$centerId/status", mapOf("active" to false), root).expect(200)
		assertEquals(
			listOf("active: true > false", "logins: +Center Desk", "teachers: -Test User", "teachers: +Test User", "students: -Omar Hassan", "students: +Omar Hassan"),
			log("CENTER", centerId).flatMap { it.texts() },
		)
		api.call("DELETE", "/api/centers/$centerId", token = root).expect(200)
		assertEquals("DELETED", log("CENTER", centerId).first()["action"].asString())
	}

	@Test
	fun `the log shows what changed in the places and prices of a teacher`() {
		val (id, teacher) = signIn("TEACHER")
		api.call("PATCH", "/api/me/teacher/profile", mapOf("grades" to listOf("PREP_1")), teacher).expect(200)
		fun save(address: String, price: Int) {
			val body = mapOf(
				"places" to listOf(mapOf("place" to "TEACHER_HOME", "address" to address)),
				"prices" to listOf(mapOf("grade" to "PREP_1", "place" to "TEACHER_HOME", "oneSession" to price, "severalSessions" to 90, "term" to 80, "fullYear" to 70)),
			)
			placesAndPrices.replace(id, json.readValue(json.writeValueAsString(body), com.elmistr.backend.requests.PlacesAndPricesRequest::class.java))
		}
		save("1 Nile Street", 100)
		assertEquals(
			listOf("placeDetails: +TEACHER_HOME 1 Nile Street", "prices: +PREP_1 TEACHER_HOME 100 90 80 70", "teachingPlaces: +TEACHER_HOME"),
			log("USER", id).first().texts().sorted(),
		)
		save("2 Nile Street", 120)
		assertEquals(
			listOf(
				"placeDetails: +TEACHER_HOME 2 Nile Street, -TEACHER_HOME 1 Nile Street",
				"prices: +PREP_1 TEACHER_HOME 120 90 80 70, -PREP_1 TEACHER_HOME 100 90 80 70",
			),
			log("USER", id).first().texts().sorted(),
		)
		val entries = log("USER", id).size
		save("2 Nile Street", 120)
		assertEquals(entries, log("USER", id).size)
	}

	@Autowired lateinit var placesAndPrices: com.elmistr.backend.services.PlacesAndPricesService
	@Autowired lateinit var transactions: org.springframework.transaction.PlatformTransactionManager
	@Autowired lateinit var users: com.elmistr.backend.repositories.UserRepository
}
