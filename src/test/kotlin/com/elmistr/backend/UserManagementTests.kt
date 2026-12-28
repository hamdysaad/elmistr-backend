package com.elmistr.backend

import com.elmistr.backend.enums.SocialProvider
import com.elmistr.backend.services.social.SocialIdentity
import com.elmistr.backend.services.social.SocialIdentityResolver
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserManagementTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@MockitoBean lateinit var social: SocialIdentityResolver

	class Reply(val status: Int, val body: JsonNode?) {
		val code get() = body?.get("code")?.asString()
		val access get() = body!!["tokens"]["accessToken"].asString()
		val refresh get() = body!!["tokens"]["refreshToken"].asString()
		val userId get() = (body!!["user"] ?: body)["id"].asLong()
	}

	private fun call(method: String, path: String, body: Any? = null, token: String? = null): Reply {
		val builder = request(HttpMethod.valueOf(method), path)
		if (body != null) builder.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))
		if (token != null) builder.header("Authorization", "Bearer $token")
		val response = mvc.perform(builder).andReturn().response
		val text = response.contentAsString
		return Reply(response.status, if (text.isBlank()) null else json.readTree(text))
	}

	private fun expect(status: Int, reply: Reply, code: String? = null): Reply {
		assertEquals(status, reply.status, "body: ${reply.body}")
		if (code != null) assertEquals(code, reply.code)
		return reply
	}

	private val n get() = counter.incrementAndGet()
	private fun email() = "user$n@test.local"

	private fun register(role: String = "STUDENT", email: String? = email(), phone: String? = null, password: String = PASSWORD) =
		call("POST", "/api/auth/register", mapOf("fullName" to "Test User", "email" to email, "phone" to phone, "password" to password, "role" to role))

	private fun login(identifier: String, password: String = PASSWORD) =
		call("POST", "/api/auth/login", mapOf("identifier" to identifier, "password" to password))

	private fun root() = expect(200, login("root@test.local", "root-password")).access

	private fun createAs(token: String, role: String, email: String = email()) = call(
		"POST", "/api/users",
		mapOf("fullName" to "Made By Admin", "email" to email, "password" to PASSWORD, "roles" to listOf(role)), token,
	)

	private fun admin(): String = email().let { expect(201, createAs(root(), "ADMIN", it)); login(it).access }

	private fun socialLogin(token: String, role: String? = null) =
		call("POST", "/api/auth/social", mapOf("provider" to "GOOGLE", "token" to token, "role" to role))

	private fun google(token: String, id: String, email: String?, verified: Boolean) {
		given(social.resolve(SocialProvider.GOOGLE, token))
			.willReturn(SocialIdentity(SocialProvider.GOOGLE, id, email, verified, "Social Person"))
	}

	@Test
	fun `registers and signs in by email or phone in any common format`() {
		val email = email()
		expect(201, register(email = email, phone = "010 1234-5678"))
		expect(200, login(email.uppercase()))
		listOf("01012345678", "+201012345678", "00201012345678").forEach { expect(200, login(it)) }
		expect(401, login(email, "wrong-password"), "BAD_CREDENTIALS")
		expect(401, login("nobody@test.local"), "BAD_CREDENTIALS")
		expect(401, login("not a phone"), "BAD_CREDENTIALS")
		expect(409, register(email = email), "EMAIL_IN_USE")
		expect(409, register(phone = "+20 1012345678"), "PHONE_IN_USE")
	}

	@Test
	fun `rejects invalid registrations`() {
		expect(400, register(email = null), "IDENTIFIER_REQUIRED")
		expect(400, register(email = "not-an-email"), "VALIDATION_FAILED")
		expect(400, register(phone = "12345"), "INVALID_PHONE")
		expect(400, register(password = "short"), "VALIDATION_FAILED")
		// 40 Arabic letters are 80 bytes, over the bcrypt limit.
		expect(400, register(password = "م".repeat(40)), "VALIDATION_FAILED")
		expect(403, register(role = "ADMIN"), "ROLE_NOT_ALLOWED")
		expect(403, register(role = "SUPER_ADMIN"), "ROLE_NOT_ALLOWED")
		expect(400, register(role = "NOPE"))
	}

	@Test
	fun `teacher must be approved before signing in`() {
		val email = email()
		val teacher = expect(201, register("TEACHER", email))
		assertTrue(teacher.body!!["tokens"].isNull)
		expect(403, login(email), "ACCOUNT_PENDING")
		expect(200, call("PUT", "/api/users/${teacher.userId}/status", mapOf("status" to "ACTIVE"), admin()))
		expect(200, login(email))
	}

	@Test
	fun `suspending a user ends their access immediately`() {
		val email = email()
		val user = register(email = email)
		expect(200, call("GET", "/api/me", token = user.access))
		expect(200, call("PUT", "/api/users/${user.userId}/status", mapOf("status" to "SUSPENDED"), admin()))
		expect(401, call("GET", "/api/me", token = user.access))
		expect(401, call("POST", "/api/auth/refresh", mapOf("refreshToken" to user.refresh)))
		expect(403, login(email), "ACCOUNT_SUSPENDED")
	}

	@Test
	fun `reusing a refresh token ends every session`() {
		val first = register()
		val second = expect(200, call("POST", "/api/auth/refresh", mapOf("refreshToken" to first.refresh)))
		assertNotEquals(first.refresh, second.refresh)
		expect(401, call("POST", "/api/auth/refresh", mapOf("refreshToken" to first.refresh)), "INVALID_REFRESH_TOKEN")
		expect(401, call("POST", "/api/auth/refresh", mapOf("refreshToken" to second.refresh)), "INVALID_REFRESH_TOKEN")
	}

	@Test
	fun `logout and password change revoke refresh tokens`() {
		val email = email()
		val user = register(email = email)
		expect(204, call("POST", "/api/auth/logout", mapOf("refreshToken" to user.refresh)))
		expect(401, call("POST", "/api/auth/refresh", mapOf("refreshToken" to user.refresh)))

		val again = login(email)
		val wrong = mapOf("currentPassword" to "nope", "newPassword" to "new-password")
		expect(400, call("PUT", "/api/me/password", wrong, again.access), "WRONG_PASSWORD")
		expect(204, call("PUT", "/api/me/password", mapOf("currentPassword" to PASSWORD, "newPassword" to "new-password"), again.access))
		expect(401, call("POST", "/api/auth/refresh", mapOf("refreshToken" to again.refresh)))
		expect(401, login(email))
		expect(200, login(email, "new-password"))
	}

	@Test
	fun `endpoints need a token and the right permission`() {
		expect(401, call("GET", "/api/me"))
		expect(401, call("GET", "/api/me", token = "garbage"))
		expect(401, call("GET", "/api/users"))
		listOf("STUDENT", "PARENT").forEach { role ->
			val token = register(role).access
			expect(200, call("GET", "/api/me", token = token))
			expect(403, call("GET", "/api/users", token = token))
			expect(403, call("GET", "/api/roles", token = token))
			expect(403, createAs(token, "STUDENT"))
		}
	}

	@Test
	fun `admin manages ordinary users but not admins`() {
		val rootToken = root()
		val rootId = call("GET", "/api/me", token = rootToken).userId
		val admin = admin()
		val adminId = call("GET", "/api/me", token = admin).userId
		val otherAdmin = expect(201, createAs(rootToken, "ADMIN")).userId
		val student = expect(201, createAs(admin, "STUDENT")).userId

		expect(200, call("PATCH", "/api/users/$student", mapOf("fullName" to "Renamed"), admin))
		expect(200, call("PUT", "/api/users/$student/roles", mapOf("roles" to listOf("PARENT", "TEACHER")), admin))

		expect(403, createAs(admin, "ADMIN"), "SUPER_ADMIN_ONLY")
		expect(403, call("PUT", "/api/users/$student/roles", mapOf("roles" to listOf("SUPER_ADMIN")), admin), "SUPER_ADMIN_ONLY")
		for (id in listOf(otherAdmin, rootId)) {
			expect(403, call("PATCH", "/api/users/$id", mapOf("email" to email()), admin), "SUPER_ADMIN_ONLY")
			expect(403, call("PUT", "/api/users/$id/status", mapOf("status" to "SUSPENDED"), admin), "SUPER_ADMIN_ONLY")
			expect(403, call("PUT", "/api/users/$id/roles", mapOf("roles" to listOf("STUDENT")), admin), "SUPER_ADMIN_ONLY")
		}
		expect(403, call("PUT", "/api/users/$adminId/roles", mapOf("roles" to listOf("SUPER_ADMIN")), admin), "CANNOT_CHANGE_SELF")
		expect(403, call("PUT", "/api/users/$rootId/status", mapOf("status" to "SUSPENDED"), rootToken), "CANNOT_CHANGE_SELF")
		expect(404, call("GET", "/api/users/999999", token = admin), "USER_NOT_FOUND")
	}

	@Test
	@Transactional // Rolled back, so the changed permissions do not leak into other tests.
	fun `super admin changes what a role can do`() {
		val rootToken = root()
		val parent = register("PARENT").access
		expect(403, call("GET", "/api/users", token = parent))
		val body = mapOf("permissions" to listOf("USER_READ"))
		expect(403, call("PUT", "/api/roles/PARENT/permissions", body, admin()))
		expect(200, call("PUT", "/api/roles/PARENT/permissions", body, rootToken))
		expect(200, call("GET", "/api/users", token = parent))
		expect(400, call("PUT", "/api/roles/SUPER_ADMIN/permissions", body, rootToken), "SUPER_ADMIN_FIXED")
	}

	@Test
	fun `searches users`() {
		val token = admin()
		val email = email()
		register("PARENT", email, phone = "+201112223334")
		fun total(query: String) = expect(200, call("GET", "/api/users?$query", token = token)).body!!["totalItems"].asInt()
		assertEquals(1, total("search=${email.uppercase()}"))
		assertEquals(1, total("search=1112223334&role=PARENT&status=ACTIVE"))
		assertEquals(0, total("search=$email&role=STUDENT"))
		assertEquals(0, total("search=$email&status=SUSPENDED"))
		assertTrue(total("size=1") > 1)
		expect(400, call("GET", "/api/users?size=1000", token = token), "INVALID_PAGE")
	}

	@Test
	fun `social login creates an account once and then signs in to it`() {
		val email = email()
		google("new", "g-new", email, verified = true)
		expect(400, socialLogin("new"), "ROLE_REQUIRED")
		expect(403, socialLogin("new", "ADMIN"), "ROLE_NOT_ALLOWED")
		val created = expect(200, socialLogin("new", "STUDENT"))
		val user = created.body!!["user"]
		assertTrue(user["emailVerified"].asBoolean())
		assertFalse(user["hasPassword"].asBoolean())
		assertEquals(created.userId, expect(200, socialLogin("new")).userId)
		expect(401, login(email), "BAD_CREDENTIALS")

		// They can add a password without having a current one.
		expect(204, call("PUT", "/api/me/password", mapOf("newPassword" to PASSWORD), created.access))
		expect(200, login(email))
	}

	@Test
	fun `social login never takes over or shares an unverified account`() {
		val email = email()
		val owner = register(email = email)
		google("same-email", "g-same", email, verified = true)
		expect(409, socialLogin("same-email", "STUDENT"), "LINK_REQUIRED")

		val link = mapOf("provider" to "GOOGLE", "token" to "same-email")
		expect(204, call("POST", "/api/me/social-accounts", link, owner.access))
		assertEquals(owner.userId, expect(200, socialLogin("same-email")).userId)
		expect(409, call("POST", "/api/me/social-accounts", link, register().access), "SOCIAL_ACCOUNT_IN_USE")

		// An unverified address from the provider is ignored, so it cannot match an existing account.
		google("unverified", "g-unverified", email, verified = false)
		val other = expect(200, socialLogin("unverified", "PARENT"))
		assertNotEquals(owner.userId, other.userId)
		assertTrue(other.body!!["user"]["email"].isNull)
	}

	companion object {
		const val PASSWORD = "good-password"
		val counter = AtomicInteger()
	}
}
