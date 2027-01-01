package com.elmistr.backend

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MembershipTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	private val api by lazy { ApiClient(mvc, json) }
	private val admin by lazy { signIn("ADMIN").second }

	private fun signIn(role: String): Pair<UUID, String> {
		val email = Unique.email()
		val id = api.createUser(role, email).expect(201).userId
		return id to api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
	}
	private fun center(name: String): UUID =
		api.call("POST", "/api/centers", mapOf("name" to name, "address" to "1 Test Street", "lat" to 30, "lng" to 31), admin).expect(201).body!!["id"].uuid()
	private fun child(token: String): UUID = api.call(
		"POST", "/api/me/children", mapOf("firstName" to "Omar", "lastName" to "Hassan", "grade" to "PREP_3", "schoolType" to "ARABIC"), token,
	).expect(201).body!!["id"].uuid()
	private fun change(method: String, path: String, token: String = admin) = api.call(method, "/api/$path", token = token)
	/** The ids of the teachers, then of the centers. */
	private fun joined(path: String, token: String = admin): List<Set<UUID>> = api.call("GET", "/api/$path/memberships", token = token).expect(200).body!!
		.let { found -> listOf("teachers", "centers").map { list -> found[list].values().map { it["id"].uuid() }.toSet() } }

	@Test
	fun `a user and a child belong to many teachers and centers`() {
		val (userId, user) = signIn("USER")
		val childId = child(user)
		val teachers = List(2) { signIn("TEACHER").first }
		val centers = listOf(center("Join A"), center("Join B"))
		for (student in listOf("users/$userId", "children/$childId")) {
			for (id in teachers + teachers) change("PUT", "$student/teachers/$id").expect(200)
			for (id in centers + centers) change("PUT", "$student/centers/$id").expect(200)
			assertEquals(listOf(teachers.toSet(), centers.toSet()), joined(student))
		}
		assertEquals(listOf(teachers.toSet(), centers.toSet()), joined("me", user))
		assertEquals(listOf(teachers.toSet(), centers.toSet()), joined("me/children/$childId", user))
		val seen = api.call("GET", "/api/me/memberships", token = user).body!!["teachers"][0]
		assertFalse(seen.has("phone") || seen.has("email"))

		for (path in listOf("users/${teachers[0]}", "centers/${centers[0]}")) {
			val students = api.call("GET", "/api/$path/students", token = admin).expect(200).body!!
			assertEquals(setOf("USER $userId", "CHILD $childId"), students["items"].values().map { "${it["kind"].asString()} ${it["id"].uuid()}" }.toSet())
			assertFalse(students["items"].values().single { it["kind"].asString() == "CHILD" }["managedBy"].isNull)
			val second = api.call("GET", "/api/$path/students?page=1&size=1", token = admin).expect(200).body!!
			assertEquals(listOf(1, 2, 2), listOf(second["items"].size(), second["totalItems"].asInt(), second["totalPages"].asInt()))
			api.call("GET", "/api/$path/students?size=0", token = admin).expect(400, "INVALID_PAGE")
			fun found(filter: String) = api.call("GET", "/api/$path/students?$filter", token = admin).expect(200).body!!["items"].values().map { it["id"].uuid() }
			assertEquals(listOf(childId), found("grade=PREP_3"))
			assertEquals(listOf(childId), found("grade=PREP_3&search=omar"))
			assertEquals(emptyList(), found("grade=PREP_3&search=nobody"))
			assertEquals(emptyList(), found("grade=PREP_2"))
			assertEquals(2, found("grade=").size)
		}
		assertEquals(2, api.call("GET", "/api/centers/${centers[0]}", token = admin).body!!["studentCount"].asInt())
		api.call("DELETE", "/api/centers/${centers[0]}", token = admin).expect(409, "CENTER_IN_USE")

		change("DELETE", "users/$userId/teachers/${teachers[0]}").expect(200)
		change("DELETE", "users/$userId/centers/${centers[0]}").expect(200)
		assertEquals(listOf(setOf(teachers[1]), setOf(centers[1])), joined("users/$userId"))
		assertEquals(listOf(teachers.toSet(), centers.toSet()), joined("children/$childId"))
		// Removing a child also ends what they joined.
		api.call("DELETE", "/api/me/children/$childId", token = user).expect(200)
		api.call("DELETE", "/api/centers/${centers[0]}", token = admin).expect(200)
	}

	@Test
	fun `refuses what cannot be joined`() {
		val (userId, _) = signIn("USER")
		val (teacherId, _) = signIn("TEACHER")
		val centerId = center("Join Off")
		change("PUT", "users/$userId/teachers/$userId").expect(409, "NOT_A_TEACHER")
		change("PUT", "users/$teacherId/centers/$centerId").expect(409, "NOT_A_USER")
		change("PUT", "users/$userId/teachers/$UNKNOWN").expect(404, "USER_NOT_FOUND")
		change("PUT", "users/$userId/centers/$UNKNOWN").expect(404, "CENTER_NOT_FOUND")
		change("PUT", "children/$UNKNOWN/centers/$centerId").expect(404, "CHILD_NOT_FOUND")
		api.call("GET", "/api/users/$UNKNOWN/students", token = admin).expect(404, "USER_NOT_FOUND")
		api.call("GET", "/api/centers/$UNKNOWN/students", token = admin).expect(404, "CENTER_NOT_FOUND")
		api.call("PUT", "/api/users/$teacherId/status", mapOf("status" to "SUSPENDED"), admin).expect(200)
		change("PUT", "users/$userId/teachers/$teacherId").expect(409, "TEACHER_NOT_ACTIVE")
		api.call("PUT", "/api/centers/$centerId/status", mapOf("active" to false), admin).expect(200)
		change("PUT", "users/$userId/centers/$centerId").expect(400, "INVALID_CENTER")
		assertEquals(listOf(emptySet(), emptySet()), joined("users/$userId"))
	}

	@Test
	fun `only admins change them, and users see only their own`() {
		val (userId, user) = signIn("USER")
		val childId = child(user)
		val (teacherId, teacher) = signIn("TEACHER")
		val centerId = center("Join Private")
		for (student in listOf("users/$userId", "children/$childId")) {
			for (target in listOf("teachers/$teacherId", "centers/$centerId")) for (method in listOf("PUT", "DELETE")) {
				change(method, "$student/$target", user).expect(403)
			}
			change("GET", "$student/memberships", user).expect(403)
		}
		change("GET", "users/$teacherId/students", teacher).expect(403)
		change("GET", "me/memberships", teacher).expect(403)
		change("GET", "me/children/$childId/memberships", teacher).expect(403)
		change("GET", "me/children/$childId/memberships", signIn("USER").second).expect(404, "CHILD_NOT_FOUND")
	}

	private fun centerAccount(centerId: UUID): Pair<UUID, String> {
		val email = Unique.email()
		val id = api.createCenterAccount(centerId, email, admin).expect(201).userId
		return id to api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
	}
	private fun ids(path: String, token: String): List<UUID> =
		api.call("GET", path, token = token).expect(200).body!!["items"].values().map { it["id"].uuid() }

	@Test
	fun `teachers and centers see their own students and nobody else's`() {
		val (userId, user) = signIn("USER")
		val childId = child(user)
		val (otherId, _) = signIn("USER")
		val (teacherId, teacher) = signIn("TEACHER")
		val (_, stranger) = signIn("TEACHER")
		val centerId = center("Own Students")
		val (_, desk) = centerAccount(centerId)
		val (_, otherDesk) = centerAccount(center("Other Students"))
		change("PUT", "users/$userId/teachers/$teacherId").expect(200)
		change("PUT", "children/$childId/teachers/$teacherId").expect(200)
		change("PUT", "users/$otherId/centers/$centerId").expect(200)
		change("PUT", "centers/$centerId/teachers/$teacherId").expect(200)

		// "Omar Hassan", the child, comes before "Test User".
		assertEquals(listOf(childId, userId), ids("/api/me/students", teacher))
		assertEquals(listOf(userId, childId), ids("/api/me/students?sort=name,desc", teacher))
		assertEquals(listOf(childId), ids("/api/me/students?search=OMAR", teacher))
		assertEquals(listOf(userId), ids("/api/me/students?page=1&size=1", teacher))
		assertEquals(emptyList(), ids("/api/me/students?search=%25", teacher))
		assertEquals(2, ids("/api/me/students?sort=grade", teacher).size)
		api.call("GET", "/api/me/students?sort=managed_by", token = teacher).expect(400, "INVALID_SORT")
		assertEquals(emptyList(), ids("/api/me/students", stranger))
		assertEquals(listOf(otherId), ids("/api/me/students", desk))
		assertEquals(emptyList(), ids("/api/me/students", otherDesk))
		assertEquals(listOf(teacherId), ids("/api/me/center/teachers", desk))
		assertEquals(emptyList(), ids("/api/me/center/teachers?search=nobody", desk))
		assertEquals(emptyList(), ids("/api/me/center/teachers", otherDesk))
		assertEquals(centerId, api.call("GET", "/api/me/center", token = desk).expect(200).body!!["id"].uuid())
		for (path in listOf("/api/me/students", "/api/me/center/teachers")) {
			val seen = api.call("GET", path, token = desk).body!!["items"][0]
			assertFalse(seen.has("phone") || seen.has("email"))
		}
		api.call("GET", "/api/me/students", token = user).expect(403)
		for (path in listOf("/api/me/center", "/api/me/center/teachers")) for (token in listOf(user, teacher, admin)) {
			api.call("GET", path, token = token).expect(403)
		}
	}

	@Test
	fun `a center account comes only from its center and stops with it`() {
		val centerId = center("Accounts")
		val (deskId, desk) = centerAccount(centerId)
		val (userId, _) = signIn("USER")
		val listed = api.call("GET", "/api/centers/$centerId/accounts", token = admin).expect(200).body!!
		assertEquals(listOf(deskId to centerId), listed.values().map { it["id"].uuid() to it["managedCenterId"].uuid() })

		api.createUser("CENTER", token = admin).expect(400, "CENTER_ROLE_FIXED")
		api.call("PUT", "/api/users/$userId/roles", mapOf("roles" to listOf("USER", "CENTER")), admin).expect(400, "CENTER_ROLE_FIXED")
		api.call("PUT", "/api/users/$deskId/roles", mapOf("roles" to listOf("USER")), admin).expect(400, "CENTER_ROLE_FIXED")
		api.createCenterAccount(centerId, null, admin).expect(400, "IDENTIFIER_REQUIRED")
		api.createCenterAccount(UNKNOWN, Unique.email(), admin).expect(404, "CENTER_NOT_FOUND")

		// A refused deletion leaves the account working.
		change("PUT", "users/$userId/centers/$centerId").expect(200)
		api.call("DELETE", "/api/centers/$centerId", token = admin).expect(409, "CENTER_IN_USE")
		api.call("GET", "/api/me/center", token = desk).expect(200)
		change("DELETE", "users/$userId/centers/$centerId").expect(200)
		api.call("DELETE", "/api/centers/$centerId", token = admin).expect(200)
		api.call("GET", "/api/me/center", token = desk).expect(401)
		assertEquals("SUSPENDED", api.call("GET", "/api/users/$deskId", token = admin).expect(200).body!!["status"].asString())
	}

	@Test
	fun `an admin resets the password of a center account and of nobody else`() {
		val centerId = center("Reset")
		val email = Unique.email()
		val deskId = api.createCenterAccount(centerId, email, admin).expect(201).userId
		fun login(password: String) = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to password))
		fun reset(center: UUID, account: UUID, password: String = "new-password-2", token: String = admin) =
			api.call("PUT", "/api/centers/$center/accounts/$account/password", mapOf("password" to password), token)
		val before = login(ApiClient.PASSWORD).expect(200)

		reset(centerId, deskId, "short").expect(400, "VALIDATION_FAILED")
		reset(centerId, deskId, token = before.access).expect(403)
		reset(center("Reset Other"), deskId).expect(404, "USER_NOT_FOUND")
		for (role in listOf("USER", "TEACHER", "ADMIN")) reset(centerId, signIn(role).first).expect(404, "USER_NOT_FOUND")
		api.call("POST", "/api/auth/refresh", mapOf("refreshToken" to before.refresh)).expect(200).let { still ->
			reset(centerId, deskId).expect(200)
			api.call("POST", "/api/auth/refresh", mapOf("refreshToken" to still.refresh)).expect(401)
		}
		login(ApiClient.PASSWORD).expect(401)
		login("new-password-2").expect(200)
	}

	@Test
	fun `a center opens the details of its own students and teachers only`() {
		val (userId, user) = signIn("USER")
		val childId = child(user)
		val (teacherId, teacher) = signIn("TEACHER")
		val (elsewhereId, _) = signIn("TEACHER")
		val centerId = center("Details")
		val (_, desk) = centerAccount(centerId)
		val (_, otherDesk) = centerAccount(center("Details Other"))
		change("PUT", "centers/$centerId/teachers/$teacherId").expect(200)
		for (id in listOf(teacherId, elsewhereId)) change("PUT", "children/$childId/teachers/$id").expect(200)
		change("PUT", "children/$childId/centers/$centerId").expect(200)
		// Learns with the teacher, but not at this center.
		change("PUT", "users/$userId/teachers/$teacherId").expect(200)

		val student = change("GET", "me/center/students/CHILD/$childId", desk).expect(200).body!!
		assertEquals(listOf("Omar Hassan", "PREP_3", "ARABIC", "Test User"), listOf("fullName", "grade", "schoolType", "managedBy").map { student[it].asString() })
		assertEquals(listOf(teacherId), student["teachers"].values().map { it["id"].uuid() })
		val found = change("GET", "me/center/teachers/$teacherId", desk).expect(200).body!!
		assertEquals(teacherId, found["id"].uuid())
		assertEquals(listOf(childId), ids("/api/me/center/teachers/$teacherId/students", desk))
		for (seen in listOf(student, found)) assertFalse(Regex("phone|email|address|@test").containsMatchIn(seen.toString()), "$seen")

		change("GET", "me/center/students/USER/$userId", desk).expect(404, "USER_NOT_FOUND")
		change("GET", "me/center/students/CHILD/$childId", otherDesk).expect(404, "CHILD_NOT_FOUND")
		for (path in listOf("teachers/$elsewhereId", "teachers/$elsewhereId/students")) change("GET", "me/center/$path", desk).expect(404, "USER_NOT_FOUND")
		change("GET", "me/center/teachers/$teacherId", otherDesk).expect(404, "USER_NOT_FOUND")
		change("GET", "me/center/students/OTHER/1", desk).expect(400)
		change("GET", "me/center/students/CHILD/$childId", teacher).expect(403)

		change("PUT", "users/$userId/centers/$centerId").expect(200)
		change("GET", "me/center/students/USER/$userId", desk).expect(200)
		assertEquals(listOf(childId, userId), ids("/api/me/center/teachers/$teacherId/students", desk))
	}

	@Test
	fun `the accounts of a center stop while it is not active`() {
		val centerId = center("Switched Off")
		val emails = List(2) { Unique.email() }
		val (deskId, suspendedId) = emails.map { api.createCenterAccount(centerId, it, admin).expect(201).userId }
		fun login(email: String = emails[0], password: String = ApiClient.PASSWORD) =
			api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to password))
		fun activate(active: Boolean) = api.call("PUT", "/api/centers/$centerId/status", mapOf("active" to active), admin).expect(200)
		val session = login().expect(200)
		val (_, otherDesk) = centerAccount(center("Still On"))
		api.call("PUT", "/api/users/$suspendedId/status", mapOf("status" to "SUSPENDED"), admin).expect(200)

		activate(false)
		change("GET", "me/center", session.access).expect(401)
		api.call("POST", "/api/auth/refresh", mapOf("refreshToken" to session.refresh)).expect(403, "CENTER_NOT_ACTIVE")
		login().expect(403, "CENTER_NOT_ACTIVE")
		// Someone without the password learns nothing about the center.
		login(password = "wrong-password-1").expect(401, "BAD_CREDENTIALS")
		change("GET", "me/center", otherDesk).expect(200)
		assertEquals("ACTIVE", change("GET", "users/$deskId").expect(200).body!!["status"].asString())

		activate(true)
		change("GET", "me/center", login().expect(200).access).expect(200)
		login(emails[1]).expect(403, "ACCOUNT_SUSPENDED")
	}

	@Test
	fun `a center edits itself but nothing only admins decide`() {
		val centerId = center("Edits Itself")
		val otherId = center("Left Alone")
		val (_, desk) = centerAccount(centerId)
		val changed = api.call("PATCH", "/api/me/center", mapOf("name" to "Edited", "lat" to 29.5, "lng" to 30.5), desk).expect(200).body!!
		assertEquals(listOf("$centerId", "Edited", "1 Test Street", "29.5"), listOf("id", "name", "address", "lat").map { changed[it].asString() })
		api.call("PATCH", "/api/me/center", mapOf("name" to " "), desk).expect(400, "VALIDATION_FAILED")
		assertEquals("Left Alone", change("GET", "centers/$otherId").body!!["name"].asString())

		val image = java.io.ByteArrayOutputStream().also {
			javax.imageio.ImageIO.write(java.awt.image.BufferedImage(20, 20, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", it)
		}.toByteArray()
		fun upload(path: String, token: String) = mvc.perform(
			org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(path)
				.file(org.springframework.mock.web.MockMultipartFile("file", image)).header("Authorization", "Bearer $token"),
		).andReturn().response
		val own = json.readTree(upload("/api/me/center/media", desk).also { assertEquals(201, it.status) }.contentAsString)["data"]["id"].uuid()
		val foreign = json.readTree(upload("/api/centers/$otherId/media", admin).contentAsString)["data"]["id"].uuid()
		change("DELETE", "me/center/media/$foreign", desk).expect(404, "FILE_NOT_FOUND")
		change("DELETE", "me/center/media/$own", desk).expect(200)
		assertEquals(403, upload("/api/me/center/media", admin).status)

		api.call("PATCH", "/api/centers/$centerId", mapOf("name" to "Mine"), desk).expect(403)
		api.call("PUT", "/api/centers/$centerId/status", mapOf("active" to false), desk).expect(403)
		change("DELETE", "centers/$centerId", desk).expect(403)
	}

	@Test
	fun `a center adds only a student whose account and name it knows`() {
		val email = Unique.email()
		val userId = api.createUser("USER", email).expect(201).userId
		val user = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
		val childId = child(user)
		val centerId = center("Adds Students")
		val (_, desk) = centerAccount(centerId)
		fun add(identifier: String, name: String, token: String = desk) =
			api.call("POST", "/api/me/center/students", mapOf("identifier" to identifier, "name" to name), token)

		// The same answer whichever part is wrong.
		val wrongName = add(email, "Someone").expect(404, "STUDENT_NOT_FOUND").body
		assertEquals(wrongName, add("nobody@test.local", "Omar").expect(404).body)
		assertEquals(wrongName, add("not a phone", "Omar").expect(404).body)
		add(email, " ").expect(400, "VALIDATION_FAILED")
		assertEquals(emptyList(), ids("/api/me/students", desk))

		assertEquals(childId, add(" ${email.uppercase()} ", " omar  HASSAN ").expect(200).body!!["id"].uuid())
		add(email, "Omar").expect(200)
		assertEquals(listOf(childId), ids("/api/me/students", desk))
		add(email, "Test").expect(200)
		assertEquals(listOf(childId, userId), ids("/api/me/students", desk))
		// Two children with the same first name need the full one.
		api.call("POST", "/api/me/children", mapOf("firstName" to "Omar", "lastName" to "Ali", "grade" to "PREP_1", "schoolType" to "ARABIC"), user).expect(201)
		add(email, "Omar").expect(409, "SEVERAL_STUDENTS")
		add(email, "Omar Ali").expect(200)

		val (_, otherDesk) = centerAccount(center("Other Adds"))
		change("DELETE", "me/center/students/CHILD/$childId", otherDesk).expect(404, "CHILD_NOT_FOUND")
		change("DELETE", "me/center/students/CHILD/$childId", desk).expect(200)
		change("GET", "me/center/students/CHILD/$childId", desk).expect(404)
		change("GET", "children/$childId").expect(200)

		// Teachers, admins and suspended users are not found either.
		for (role in listOf("TEACHER", "ADMIN")) Unique.email().let { api.createUser(role, it).expect(201); add(it, "Test").expect(404, "STUDENT_NOT_FOUND") }
		api.call("PUT", "/api/users/$userId/status", mapOf("status" to "SUSPENDED"), admin).expect(200)
		add(email, "Omar Hassan").expect(404, "STUDENT_NOT_FOUND")
		add(email, "Omar", user).expect(401)
		add(email, "Omar", signIn("TEACHER").second).expect(403)
	}
}
