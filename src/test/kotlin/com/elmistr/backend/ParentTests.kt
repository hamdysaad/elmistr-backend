package com.elmistr.backend

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Parents with their children, for admins and for the teachers and centers of the children. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ParentTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	private val api by lazy { ApiClient(mvc, json) }
	private val admin by lazy { account("ADMIN").token }

	private class Account(val id: UUID, val token: String, val email: String)

	private fun account(role: String): Account {
		val email = Unique.email()
		val id = api.createUser(role, email, phone = Unique.phone()).expect(201).userId
		return Account(id, api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access, email)
	}

	private fun Account.child(first: String): UUID = api.call(
		"POST", "/api/me/children", mapOf("firstName" to first, "lastName" to "Hassan", "grade" to "PREP_3", "schoolType" to "ARABIC"), token,
	).expect(201).body!!["id"].uuid()

	private fun join(child: UUID, teacher: Account) = api.call("PUT", "/api/children/$child/teachers/${teacher.id}", token = admin).expect(200)
	private fun list(path: String, token: String = admin): List<JsonNode> = api.call("GET", "/api/$path", token = token).expect(200).body!!["items"].values().toList()
	private fun names(parent: JsonNode) = parent["children"].values().map { it["fullName"].asString() }

	@Test
	fun `an admin sees parents with their children, and finds them by either`() {
		val parent = account("USER")
		val omar = parent.child("Omar")
		parent.child("Aya")
		val childless = account("USER")
		fun found(search: String) = list("parents?search=$search")

		val shown = found(parent.email).single()
		assertEquals(listOf("${parent.id}", "Test User", parent.email, "ACTIVE", "false"), listOf("id", "fullName", "email", "status", "invited").map { shown[it].asString() })
		assertEquals(listOf("Aya Hassan", "Omar Hassan"), names(shown))
		assertEquals(emptyList(), found(childless.email))
		assertTrue(parent.id in found("omar hassan").map { it["id"].uuid() })
		assertTrue(list("parents?sort=name&size=100").isNotEmpty())
		api.call("GET", "/api/parents?sort=phone", token = admin).expect(400, "INVALID_SORT")

		// Neither a deleted child nor a parent without any is left.
		api.call("DELETE", "/api/me/children/$omar", token = parent.token).expect(200)
		assertEquals(listOf("Aya Hassan"), names(found(parent.email).single()))
		api.call("DELETE", "/api/me/children/${shown["children"][0]["id"].uuid()}", token = parent.token).expect(200)
		assertEquals(emptyList(), found(parent.email))
	}

	@Test
	fun `a teacher has the parents of their own students, with their phone number but no email`() {
		val teacher = account("TEACHER")
		val parent = account("USER")
		join(parent.child("Omar"), teacher)
		parent.child("Aya")
		val other = account("USER").also { join(it.child("Farida"), account("TEACHER")) }

		val forAdmin = list("users/${teacher.id}/parents").single()
		assertEquals(listOf(parent.email), listOf(forAdmin["email"].asString()))
		// Only the child who learns with them.
		assertEquals(listOf("Omar Hassan"), names(forAdmin))

		val own = list("me/parents", teacher.token).single()
		assertEquals(listOf("${parent.id}", "Test User"), listOf("id", "fullName").map { own[it].asString() })
		assertEquals(listOf("Omar Hassan"), names(own))
		val phone = db.queryForObject("select phone from users where id = ?", String::class.java, "${parent.id}")!!
		assertEquals(phone, own["phone"].asString())
		assertTrue(listOf("email", "status", "invited").all { own[it].isNull })
		assertEquals("Test User", list("me/students", teacher.token).single()["managedBy"].asString())
		fun found(search: String) = list("me/parents?search=$search", teacher.token).size
		// What they cannot see or do not teach is not found either.
		assertEquals(listOf(1, 1, 1, 0, 0, 0), listOf("omar", "test", phone.drop(2), "aya", "farida", parent.email).map(::found))

		api.call("GET", "/api/parents", token = teacher.token).expect(403)
		api.call("GET", "/api/users/${teacher.id}/parents", token = teacher.token).expect(403)
		api.call("GET", "/api/me/parents", token = other.token).expect(403)
		api.call("GET", "/api/users/${UUID.randomUUID()}/parents", token = admin).expect(404, "USER_NOT_FOUND")
	}

	@Test
	fun `a teacher who added a child by phone sees the parent once the parent has filled in the child`() {
		val teacher = account("TEACHER")
		val parent = account("USER")
		val child = parent.child("Omar")
		join(child, teacher)
		// As a teacher leaves it.
		db.update("update children set created_by = ?, school_type = null where id = ?", "${teacher.id}", "$child")
		fun parentName() = list("me/parents", teacher.token).single()["fullName"].let { if (it.isNull) null else it.asString() }
		fun managedBy() = list("me/students", teacher.token).single()["managedBy"].let { if (it.isNull) null else it.asString() }

		assertEquals(listOf(null, null), listOf(parentName(), managedBy()))
		val phone = db.queryForObject("select phone from users where id = ?", String::class.java, "${parent.id}")!!
		assertTrue(list("me/parents", teacher.token).single()["phone"].isNull)
		assertEquals(listOf(0, 0), listOf("test", phone.drop(2)).map { list("me/parents?search=$it", teacher.token).size })
		assertEquals(1, list("me/parents?search=omar", teacher.token).size)
		assertEquals("Test User", list("users/${teacher.id}/parents").single()["fullName"].asString(), "an admin sees it")
		// Another teacher of the child did not enter the number.
		val colleague = account("TEACHER").also { join(child, it) }
		assertEquals("Test User", list("me/parents", colleague.token).single()["fullName"].asString())

		api.call("PATCH", "/api/me/children/$child", mapOf("schoolType" to "ARABIC"), parent.token).expect(200)
		assertEquals(listOf("Test User", "Test User"), listOf(parentName(), managedBy()))
		assertEquals(1, list("me/parents?search=test", teacher.token).size)
	}

	@Test
	fun `a center has the parents of its own students`() {
		val center = api.call("POST", "/api/centers", mapOf("name" to "Parents center", "address" to "1 Test Street", "lat" to 30, "lng" to 31), admin).expect(201).body!!["id"].uuid()
		val email = Unique.email()
		api.createCenterAccount(center, email, admin).expect(201)
		val desk = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
		assertEquals(emptyList(), list("me/parents", desk))
		val parent = account("USER")
		api.call("PUT", "/api/children/${parent.child("Omar")}/centers/$center", token = admin).expect(200)
		val shown = list("me/parents?search=test", desk).single()
		assertEquals(parent.id, shown["id"].uuid())
		assertTrue(shown["email"].isNull && shown["phone"].isNull)
		val phone = db.queryForObject("select phone from users where id = ?", String::class.java, "${parent.id}")!!
		assertEquals(listOf(0, 0), listOf(parent.email, phone.drop(2)).map { list("me/parents?search=$it", desk).size }, "what they cannot see is not found")
	}
}
