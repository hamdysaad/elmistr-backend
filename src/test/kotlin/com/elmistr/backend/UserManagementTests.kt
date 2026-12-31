package com.elmistr.backend

import com.elmistr.backend.enums.SocialProvider
import com.elmistr.backend.services.social.SocialIdentity
import com.elmistr.backend.services.social.SocialIdentityResolver
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserManagementTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@MockitoBean lateinit var social: SocialIdentityResolver

	private fun call(method: String, path: String, body: Any? = null, token: String? = null) = ApiClient(mvc, json).call(method, path, body, token)

	private fun expect(status: Int, reply: Reply, code: String? = null): Reply {
		assertEquals(status, reply.status, "body: ${reply.body}")
		if (code != null) assertEquals(code, reply.code)
		return reply
	}

	private fun email() = Unique.email()

	/** Creates an account and signs in to it. */
	private fun member(role: String = "USER", email: String = email(), phone: String? = null): Reply {
		expect(201, ApiClient(mvc, json).createUser(role, email, phone))
		return expect(200, login(email))
	}

	private fun login(identifier: String, password: String = PASSWORD) =
		call("POST", "/api/auth/login", mapOf("identifier" to identifier, "password" to password))

	private fun root() = expect(200, login("root@test.local", "root-password")).access

	private fun createAs(token: String, role: String, email: String = email()) = call(
		"POST", "/api/users",
		mapOf("firstName" to "Made", "lastName" to "By Admin", "email" to email, "password" to PASSWORD, "roles" to listOf(role)), token,
	)

	private fun admin(): String = email().let { expect(201, createAs(root(), "ADMIN", it)); login(it).access }

	private fun socialLogin(token: String, role: String? = null) =
		call("POST", "/api/auth/social", mapOf("provider" to "GOOGLE", "token" to token, "role" to role))

	private fun google(token: String, id: String, email: String?, verified: Boolean) {
		given(social.resolve(SocialProvider.GOOGLE, token))
			.willReturn(SocialIdentity(SocialProvider.GOOGLE, id, email, verified, "Social Person"))
	}

	@Test
	fun `signs in by email or phone in any common format`() {
		val email = email()
		member(email = email, phone = "010 1234-5678")
		expect(200, login(email.uppercase()))
		listOf("01012345678", "+201012345678", "00201012345678").forEach { expect(200, login(it)) }
		expect(401, login(email, "wrong-password"), "BAD_CREDENTIALS")
		expect(401, login("nobody@test.local"), "BAD_CREDENTIALS")
		expect(401, login("not a phone"), "BAD_CREDENTIALS")
	}

	@Test
	fun `a teacher and a user can have the same phone and email`() {
		val api = ApiClient(mvc, json)
		val (email, phone) = email() to Unique.phone()
		val teacher = expect(201, api.createUser("TEACHER", email, phone, "teacher-pass-1")).userId
		val user = expect(201, api.createUser("USER", email, phone, "parent-pass-1")).userId
		fun mobile(identifier: String, password: String, role: String) = call(
			"POST", "/api/auth/login/mobile",
			mapOf("identifier" to identifier, "password" to password, "role" to role, "device" to mapOf("name" to "Phone", "platform" to "ANDROID")),
		)
		for (identifier in listOf(email, phone)) {
			assertEquals(teacher, expect(200, mobile(identifier, "teacher-pass-1", "TEACHER")).userId)
			assertEquals(user, expect(200, mobile(identifier, "parent-pass-1", "USER")).userId)
			expect(401, mobile(identifier, "parent-pass-1", "TEACHER"), "BAD_CREDENTIALS")
			expect(401, mobile(identifier, "teacher-pass-1", "USER"), "BAD_CREDENTIALS")
		}
		// Each role only once, and an admin or center never shares them.
		for (role in listOf("TEACHER", "USER", "ADMIN")) {
			expect(409, api.createUser(role, email), "EMAIL_IN_USE")
			expect(409, api.createUser(role, phone = phone), "PHONE_IN_USE")
		}
		val onlyEmail = email()
		expect(201, api.createUser("TEACHER", onlyEmail))
		val second = expect(201, api.createUser("USER", onlyEmail)).userId
		expect(409, call("PUT", "/api/users/$second/roles", mapOf("roles" to listOf("TEACHER")), api.root()), "EMAIL_IN_USE")
	}

	@Test
	fun `a social account signs in to an account for each app`() {
		val email = email()
		google("both", "g-both", email, verified = true)
		val teacher = expect(200, socialLogin("both", "TEACHER")).userId
		val user = expect(200, socialLogin("both", "USER")).userId
		assertNotEquals(teacher, user)
		assertEquals(teacher, expect(200, socialLogin("both", "TEACHER")).userId)
		assertEquals(user, expect(200, socialLogin("both", "USER")).userId)
		assertEquals(teacher, expect(200, socialLogin("both")).userId)
		expect(409, call("POST", "/api/me/social-accounts", mapOf("provider" to "GOOGLE", "token" to "both"), member().access), "SOCIAL_ACCOUNT_IN_USE")
	}

	@Test
	fun `rejects invalid new users`() {
		val api = ApiClient(mvc, json)
		val email = email()
		expect(201, api.createUser("USER", email, phone = "+201098765432"))
		expect(409, api.createUser("USER", email), "EMAIL_IN_USE")
		expect(409, api.createUser("USER", phone = "010 98765432"), "PHONE_IN_USE")
		expect(400, api.createUser("USER", email = null), "IDENTIFIER_REQUIRED")
		expect(400, api.createUser("USER", email = "not-an-email"), "VALIDATION_FAILED")
		expect(400, api.createUser("USER", phone = "12345"), "INVALID_PHONE")
		// Too short, no number, and 40 Arabic letters, which are 80 bytes: over the bcrypt limit.
		for (password in listOf("short1", "no-number-here", "م".repeat(40) + "1")) {
			expect(400, api.createUser("USER", password = password), "VALIDATION_FAILED")
		}
	}

	@Test
	fun `suspending a user ends their access immediately`() {
		val email = email()
		val user = member(email = email)
		expect(200, call("GET", "/api/me", token = user.access))
		expect(200, call("PUT", "/api/users/${user.userId}/status", mapOf("status" to "SUSPENDED"), admin()))
		expect(401, call("GET", "/api/me", token = user.access))
		expect(401, call("POST", "/api/auth/refresh", mapOf("refreshToken" to user.refresh)))
		expect(403, login(email), "ACCOUNT_SUSPENDED")
	}

	@Test
	fun `reusing a refresh token ends every session`() {
		val first = member()
		val second = expect(200, call("POST", "/api/auth/refresh", mapOf("refreshToken" to first.refresh)))
		assertNotEquals(first.refresh, second.refresh)
		expect(401, call("POST", "/api/auth/refresh", mapOf("refreshToken" to first.refresh)), "INVALID_REFRESH_TOKEN")
		expect(401, call("POST", "/api/auth/refresh", mapOf("refreshToken" to second.refresh)), "INVALID_REFRESH_TOKEN")
	}

	@Test
	fun `logout and password change revoke refresh tokens`() {
		val email = email()
		val user = member(email = email)
		expect(200, call("POST", "/api/auth/logout", mapOf("refreshToken" to user.refresh)))
		expect(401, call("POST", "/api/auth/refresh", mapOf("refreshToken" to user.refresh)))

		val again = login(email)
		val wrong = mapOf("currentPassword" to "nope", "newPassword" to "new-password-2")
		expect(400, call("PUT", "/api/me/password", wrong, again.access), "WRONG_PASSWORD")
		expect(200, call("PUT", "/api/me/password", mapOf("currentPassword" to PASSWORD, "newPassword" to "new-password-2"), again.access))
		expect(200, call("POST", "/api/auth/refresh", mapOf("refreshToken" to again.refresh)))
		expect(401, login(email))
		expect(200, login(email, "new-password-2"))
	}

	@Test
	fun `endpoints need a token and the right permission`() {
		expect(401, call("GET", "/api/me"))
		expect(401, call("GET", "/api/me", token = "garbage"))
		expect(401, call("GET", "/api/users"))
		listOf("TEACHER", "USER").forEach { role ->
			val token = member(role).access
			expect(200, call("GET", "/api/me", token = token))
			expect(403, call("GET", "/api/users", token = token))
			expect(403, call("GET", "/api/roles", token = token))
			expect(403, createAs(token, "USER"))
		}
	}

	@Test
	fun `admin manages ordinary users but not admins`() {
		val rootToken = root()
		val rootId = call("GET", "/api/me", token = rootToken).userId
		val admin = admin()
		val adminId = call("GET", "/api/me", token = admin).userId
		val otherAdmin = expect(201, createAs(rootToken, "ADMIN")).userId
		val student = expect(201, createAs(admin, "USER")).userId

		expect(200, call("PATCH", "/api/users/$student", mapOf("firstName" to "Renamed"), admin))
		expect(200, call("PUT", "/api/users/$student/roles", mapOf("roles" to listOf("USER", "TEACHER")), admin))

		expect(403, createAs(admin, "ADMIN"), "SUPER_ADMIN_ONLY")
		expect(403, call("PUT", "/api/users/$student/roles", mapOf("roles" to listOf("SUPER_ADMIN")), admin), "SUPER_ADMIN_ONLY")
		for (id in listOf(otherAdmin, rootId)) {
			expect(403, call("PATCH", "/api/users/$id", mapOf("email" to email()), admin), "SUPER_ADMIN_ONLY")
			expect(403, call("PUT", "/api/users/$id/status", mapOf("status" to "SUSPENDED"), admin), "SUPER_ADMIN_ONLY")
			expect(403, call("PUT", "/api/users/$id/roles", mapOf("roles" to listOf("USER")), admin), "SUPER_ADMIN_ONLY")
		}
		expect(403, call("PUT", "/api/users/$adminId/roles", mapOf("roles" to listOf("SUPER_ADMIN")), admin), "CANNOT_CHANGE_SELF")
		expect(403, call("PUT", "/api/users/$rootId/status", mapOf("status" to "SUSPENDED"), rootToken), "CANNOT_CHANGE_SELF")
		expect(404, call("GET", "/api/users/$UNKNOWN", token = admin), "USER_NOT_FOUND")
	}

	@Test
	@Transactional // Rolled back, so the changed permissions do not leak into other tests.
	fun `super admin changes what a role can do`() {
		val rootToken = root()
		val parent = member().access
		expect(403, call("GET", "/api/users", token = parent))
		val body = mapOf("permissions" to listOf("USER_READ"))
		expect(403, call("PUT", "/api/roles/USER/permissions", body, admin()))
		expect(200, call("PUT", "/api/roles/USER/permissions", body, rootToken))
		expect(200, call("GET", "/api/users", token = parent))
		expect(400, call("PUT", "/api/roles/SUPER_ADMIN/permissions", body, rootToken), "SUPER_ADMIN_FIXED")
	}

	@Test
	fun `searches users`() {
		val token = admin()
		val email = email()
		member("USER", email, phone = "+201112223334")
		fun total(query: String) = expect(200, call("GET", "/api/users?$query", token = token)).body!!["totalItems"].asInt()
		assertEquals(1, total("search=${email.uppercase()}"))
		assertEquals(1, total("search=1112223334&role=USER&status=ACTIVE"))
		assertEquals(0, total("search=$email&role=TEACHER"))
		assertEquals(0, total("search=$email&status=SUSPENDED"))
		assertTrue(total("size=1") > 1)
		expect(400, call("GET", "/api/users?size=1000", token = token), "INVALID_PAGE")
		for (sort in listOf("name", "email,desc", "status", "createdAt,asc", "reviewRequestedAt")) {
			expect(200, call("GET", "/api/users?sort=$sort", token = token))
		}
		for (sort in listOf("passwordHash", "firstName", "name,up")) {
			expect(400, call("GET", "/api/users?sort=$sort", token = token), "INVALID_SORT")
		}
	}

	@Test
	fun `social login creates an account once and then signs in to it`() {
		val email = email()
		google("new", "g-new", email, verified = true)
		expect(400, socialLogin("new"), "ROLE_REQUIRED")
		for (role in listOf("ADMIN", "SUPER_ADMIN")) expect(403, socialLogin("new", role), "ROLE_NOT_ALLOWED")
		val created = expect(200, socialLogin("new", "USER"))
		val user = created.body!!["user"]
		assertTrue(user["emailVerified"].asBoolean())
		assertFalse(user["hasPassword"].asBoolean())
		assertEquals(created.userId, expect(200, socialLogin("new")).userId)
		expect(401, login(email), "BAD_CREDENTIALS")

		// They can add a password without having a current one.
		expect(200, call("PUT", "/api/me/password", mapOf("newPassword" to PASSWORD), created.access))
		expect(200, login(email))
	}

	@Test
	fun `social login never takes over or shares an unverified account`() {
		val email = email()
		val owner = member(email = email)
		google("same-email", "g-same", email, verified = true)
		expect(409, socialLogin("same-email", "USER"), "LINK_REQUIRED")

		val link = mapOf("provider" to "GOOGLE", "token" to "same-email")
		expect(200, call("POST", "/api/me/social-accounts", link, owner.access))
		assertEquals(owner.userId, expect(200, socialLogin("same-email")).userId)
		expect(409, call("POST", "/api/me/social-accounts", link, member().access), "SOCIAL_ACCOUNT_IN_USE")

		// An unverified address from the provider is ignored, so it cannot match an existing account.
		google("unverified", "g-unverified", email, verified = false)
		val other = expect(200, socialLogin("unverified", "USER"))
		assertNotEquals(owner.userId, other.userId)
		assertTrue(other.body!!["user"]["email"].isNull)
	}

	companion object {
		const val PASSWORD = "good-password-1"
	}
}
