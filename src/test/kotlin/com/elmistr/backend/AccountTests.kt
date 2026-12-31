package com.elmistr.backend

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FakeSenderConfig::class)
class AccountTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var sender: FakeSender
	@Autowired lateinit var db: JdbcTemplate

	private val api by lazy { ApiClient(mvc, json) }
	private val phone = Unique.phone()

	@BeforeEach
	fun reset() {
		sender.clear()
		sender.isAvailable = true
	}

	private fun request(method: String, path: String, body: Any? = null, token: String? = null) = api.call(method, "/api$path", body, token)
	private fun askCode(purpose: String, phone: String = this.phone) = request("POST", "/auth/codes", mapOf("phone" to phone, "purpose" to purpose))
	private fun code(purpose: String, phone: String = this.phone): String { askCode(purpose, phone).expect(202); return sender.next().code }
	private fun wrong(code: String) = if (code == "000000") "000001" else "000000"
	private fun age(phone: String = this.phone, minutes: Int = 2) = db.update(
		"update phone_codes set created_at = dateadd('MINUTE', ?, created_at), expires_at = dateadd('MINUTE', ?, expires_at) where phone = ?", -minutes, -minutes, phone,
	)

	private fun form(code: String, phone: String = this.phone, vararg extra: Pair<String, Any?>) = mapOf(
		"firstName" to " Mona ", "lastName" to "Ibrahim", "phone" to phone, "code" to code,
		"password" to ApiClient.PASSWORD, "acceptTerms" to true, "deviceName" to "Samsung A54",
	) + extra

	private fun user(phone: String = this.phone) = request("POST", "/auth/register/user", form(code("SIGN_UP", phone), phone)).expect(201)
	private fun teacher() = request("POST", "/auth/register/teacher", form(code("SIGN_UP"), phone, "subjects" to listOf("MATH", "PHYSICS"))).expect(201)
	private fun login(device: String? = null, password: String = ApiClient.PASSWORD) =
		request("POST", "/auth/login", mapOf("identifier" to phone, "password" to password, "deviceName" to device))
	private fun refresh(token: String) = request("POST", "/auth/refresh", mapOf("refreshToken" to token))

	@Test
	fun `user signs up with a code`() {
		val user = user().body!!["user"]
		assertEquals("Mona Ibrahim", user["fullName"].asString())
		assertEquals("Mona", user["firstName"].asString())
		assertEquals("ACTIVE", user["status"].asString())
		assertEquals("USER", user["roles"][0].asString())
		assertTrue(user["phoneVerified"].asBoolean())
		login().expect(200)
	}

	@Test
	fun `teacher signs in while under review but has no permissions`() {
		val teacher = teacher()
		val user = teacher.body!!["user"]
		assertEquals("PENDING_APPROVAL", user["status"].asString())
		assertEquals(listOf("MATH", "PHYSICS"), user["subjects"].values().map { it.asString() })
		request("GET", "/me", token = teacher.access).expect(200)
		assertEquals("FRENCH", request("PUT", "/me/subjects", mapOf("subjects" to listOf("FRENCH")), teacher.access).expect(200).body!!["subjects"][0].asString())
		request("PUT", "/me/subjects", mapOf("subjects" to emptyList<String>()), teacher.access).expect(400, "VALIDATION_FAILED")
		refresh(teacher.refresh).expect(200)

		// Even if the teacher role is given a permission, it waits for approval.
		db.update("insert into role_permissions (role_id, permission) select id, 'USER_READ' from roles where name = 'TEACHER'")
		try {
			api.call("GET", "/api/users", token = teacher.access).expect(403)
			api.call("PUT", "/api/users/${teacher.userId}/status", mapOf("status" to "ACTIVE"), api.root()).expect(200)
			api.call("GET", "/api/users", token = teacher.access).expect(200)
		} finally {
			db.update("delete from role_permissions where permission = 'USER_READ' and role_id = (select id from roles where name = 'TEACHER')")
		}
	}

	@Test
	fun `sign-up needs the right code, the terms and valid details`() {
		val code = code("SIGN_UP")
		request("POST", "/auth/register/user", form(wrong(code))).expect(400, "INVALID_CODE")
		request("POST", "/auth/register/user", form(code, phone, "acceptTerms" to false)).expect(400, "VALIDATION_FAILED")
		request("POST", "/auth/register/teacher", form(code)).expect(400, "VALIDATION_FAILED")
		request("POST", "/auth/register/teacher", form(code, phone, "subjects" to listOf("KLINGON"))).expect(400, "INVALID_SUBJECT")
		request("POST", "/auth/register/user", form(code, Unique.phone())).expect(400, "INVALID_CODE")
		// A sign-up code cannot be used to sign in.
		request("POST", "/auth/login-with-code", mapOf("phone" to phone, "code" to code)).expect(400, "INVALID_CODE")
		request("POST", "/auth/register/user", form(code)).expect(201)
		request("POST", "/auth/register/user", form(code)).expect(400, "INVALID_CODE")
		age()
		request("POST", "/auth/register/user", form(code("SIGN_UP"))).expect(409, "PHONE_IN_USE")
	}

	@Test
	fun `codes expire, allow five guesses and are limited`() {
		val first = code("SIGN_UP")
		askCode("SIGN_UP").expect(429, "TOO_MANY_CODES")
		repeat(5) { request("POST", "/auth/register/user", form(wrong(first))).expect(400, "INVALID_CODE") }
		request("POST", "/auth/register/user", form(first)).expect(400, "INVALID_CODE")
		age()
		val second = code("SIGN_UP")
		age(minutes = 6)
		request("POST", "/auth/register/user", form(second)).expect(400, "INVALID_CODE")
		repeat(3) { code("SIGN_UP"); age() }
		askCode("LOGIN").expect(429, "TOO_MANY_CODES")
		askCode("SIGN_UP", "123").expect(400, "INVALID_PHONE")
		sender.isAvailable = false
		askCode("SIGN_UP", Unique.phone()).expect(503, "CODES_UNAVAILABLE")
	}

	@Test
	fun `requests at the same moment get one code`() {
		val pool = Executors.newFixedThreadPool(8)
		try {
			val results = pool.invokeAll(List(8) { Callable { askCode("SIGN_UP").status } }).map { it.get() }
			assertEquals(1, results.count { it == 202 }, "$results")
		} finally {
			pool.shutdown()
		}
	}

	@Test
	fun `signs in with a code without revealing who has an account`() {
		user()
		age()
		val known = askCode("LOGIN").expect(202)
		val code = sender.next().code
		val stranger = Unique.phone()
		assertEquals(known.body, askCode("LOGIN", stranger).expect(202).body)
		assertNull(sender.nextOrNull())
		askCode("LOGIN", stranger).expect(429, "TOO_MANY_CODES")
		request("POST", "/auth/login-with-code", mapOf("phone" to stranger, "code" to code)).expect(400, "INVALID_CODE")
		val body = mapOf("phone" to phone, "code" to code)
		request("POST", "/auth/login-with-code", body).expect(200)
		request("POST", "/auth/login-with-code", body).expect(400, "INVALID_CODE")
	}

	@Test
	fun `updates details and changes phone with a code`() {
		val token = user().access
		val changed = request("PATCH", "/me", mapOf("lastName" to "Hassan", "relation" to "MOTHER", "email" to Unique.email()), token).expect(200).body!!
		assertEquals("Mona Hassan", changed["fullName"].asString())
		assertEquals("MOTHER", changed["relation"].asString())
		request("PATCH", "/me", mapOf("firstName" to "  "), token).expect(400, "VALIDATION_FAILED")

		val newPhone = Unique.phone()
		request("POST", "/me/phone/code", mapOf("phone" to newPhone)).expect(401)
		request("POST", "/me/phone/code", mapOf("phone" to newPhone), token).expect(202)
		val sent = sender.next()
		assertEquals(newPhone, sent.phone)
		request("PUT", "/me/phone", mapOf("phone" to newPhone, "code" to wrong(sent.code)), token).expect(400, "INVALID_CODE")
		val updated = request("PUT", "/me/phone", mapOf("phone" to newPhone, "code" to sent.code), token).expect(200).body!!
		assertEquals(newPhone, updated["phone"].asString())
		assertTrue(updated["phoneVerified"].asBoolean())
		login().expect(401)
	}

	@Test
	fun `an email can be removed while there is a phone number`() {
		val token = user().access
		val email = Unique.email()
		request("PATCH", "/me", mapOf("email" to email), token).expect(200)
		assertEquals(email, request("PATCH", "/me", mapOf("firstName" to "Mona"), token).expect(200).body!!["email"].asString())
		assertTrue(request("PATCH", "/me", mapOf("email" to ""), token).expect(200).body!!["email"].isNull)
		request("PATCH", "/me", mapOf("email" to "not-an-email"), token).expect(400, "VALIDATION_FAILED")

		api.createUser("USER", email).expect(201) // The address is free again.
		val emailOnly = request("POST", "/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
		request("PATCH", "/me", mapOf("email" to ""), emailOnly).expect(400, "IDENTIFIER_REQUIRED")
	}

	@Test
	fun `lists devices and signs them out`() {
		val first = user()
		val second = login("Old phone").expect(200)
		// Renewing the tokens keeps the same device.
		val renewed = refresh(first.refresh).expect(200)
		val devices = request("GET", "/me/devices", token = renewed.access).expect(200).body!!.values()
		assertEquals(setOf("Samsung A54", "Old phone"), devices.map { it["name"].asString() }.toSet())
		assertEquals("Samsung A54", devices.single { it["current"].asBoolean() }["name"].asString())

		val old = devices.single { !it["current"].asBoolean() }["id"].asString()
		val stranger = user(Unique.phone())
		request("DELETE", "/me/devices/$old", token = stranger.access).expect(404, "DEVICE_NOT_FOUND")
		request("DELETE", "/me/devices/$old", token = renewed.access).expect(200)
		refresh(second.refresh).expect(401)
	}

	@Test
	fun `changing the password keeps this device and optionally the others`() {
		val me = user()
		val other = login("Other").expect(200)
		fun change(from: String, to: String, logOut: Boolean?) = request(
			"PUT", "/me/password", mapOf("currentPassword" to from, "newPassword" to to) + (logOut?.let { mapOf("logOutOtherDevices" to it) } ?: emptyMap()), me.access,
		)
		change("wrong", "second-pass-2", null).expect(400, "WRONG_PASSWORD")
		change(ApiClient.PASSWORD, "second-pass-2", false).expect(200)
		val still = refresh(other.refresh).expect(200)
		change("second-pass-2", "third-pass-3", null).expect(200)
		refresh(still.refresh).expect(401)
		login(password = "third-pass-3").expect(200)
	}

	@Test
	fun `this device survives a password change`() {
		val me = user()
		request("PUT", "/me/password", mapOf("currentPassword" to ApiClient.PASSWORD, "newPassword" to "second-pass-2"), me.access).expect(200)
		refresh(me.refresh).expect(200)
	}

	@Test
	fun `only admins change their phone number without a code`() {
		request("PATCH", "/me", mapOf("phone" to Unique.phone()), user().access).expect(403, "ACCESS_DENIED")
		val email = Unique.email()
		api.createUser("ADMIN", email).expect(201)
		val admin = request("POST", "/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
		val changed = request("PATCH", "/me", mapOf("phone" to Unique.phone()), admin).expect(200).body!!
		assertFalse(changed["phoneVerified"].asBoolean())
	}

	@Test
	fun `a user who studies has a grade of their own`() {
		val token = user().access
		fun grade(value: String, by: String = token) = request("PATCH", "/me", mapOf("grade" to value), by)
		assertEquals("SEC_3", grade("SEC_3").expect(200).body!!["grade"].asString())
		grade("SEC_9").expect(400, "INVALID_GRADE")
		assertEquals("SEC_3", request("PATCH", "/me", mapOf("firstName" to "Mona"), token).expect(200).body!!["grade"].asString())
		assertTrue(grade("").expect(200).body!!["grade"].isNull)
		val email = Unique.email()
		api.createUser("TEACHER", email).expect(201)
		val teacher = request("POST", "/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
		grade("SEC_3", teacher).expect(403)
	}

	@Test
	fun `user manages only their own children`() {
		val mona = user()
		val other = user(Unique.phone())
		val omar = mapOf("firstName" to "Omar", "lastName" to "Hassan", "grade" to "PREP_3", "schoolType" to "ARABIC")
		val id = request("POST", "/me/children", omar, mona.access).expect(201).body!!["id"].uuid()
		request("POST", "/me/children", omar + ("grade" to "PRIMARY_1"), mona.access).expect(400, "INVALID_GRADE")
		request("POST", "/me/children", omar - "grade", mona.access).expect(400, "VALIDATION_FAILED")
		request("POST", "/me/children", omar + ("firstName" to ""), mona.access).expect(400, "VALIDATION_FAILED")
		val changed = request("PATCH", "/me/children/$id", mapOf("grade" to "SEC_1", "school" to "El Nour"), mona.access).expect(200).body!!
		assertEquals("SEC_1", changed["grade"].asString())
		assertEquals("Omar", changed["firstName"].asString())
		assertTrue(request("PATCH", "/me/children/$id", mapOf("school" to ""), mona.access).expect(200).body!!["school"].isNull)

		request("GET", "/me/children/$id", token = other.access).expect(404, "CHILD_NOT_FOUND")
		request("PATCH", "/me/children/$id", mapOf("grade" to "SEC_2"), other.access).expect(404)
		request("DELETE", "/me/children/$id", token = other.access).expect(404)
		assertTrue(request("GET", "/me/children", token = other.access).expect(200).body!!["items"].isEmpty)

		assertEquals(1, api.call("GET", "/api/users/${mona.userId}/children", token = api.root()).expect(200).body!!.size())
		api.call("GET", "/api/users/${mona.userId}/children", token = mona.access).expect(403)
		api.call("GET", "/api/users/$UNKNOWN/children", token = api.root()).expect(404, "USER_NOT_FOUND")

		request("DELETE", "/me/children/$id", token = mona.access).expect(200)
		request("GET", "/me/children/$id", token = mona.access).expect(404)
	}

	@Test
	fun `lists children a page at a time`() {
		val token = user().access
		for (name in listOf("Omar", "Laila", "Ali")) {
			request("POST", "/me/children", mapOf("firstName" to name, "lastName" to "Hassan", "grade" to "PREP_1", "schoolType" to "AZHAR"), token).expect(201)
		}
		fun page(query: String) = request("GET", "/me/children$query", token = token)
		fun names(reply: Reply) = reply.expect(200).body!!["items"].values().map { it["firstName"].asString() }
		assertEquals(listOf("Omar", "Laila", "Ali"), names(page("")))
		assertEquals(listOf("Omar", "Laila"), names(page("?size=2")))
		val last = page("?page=1&size=2")
		assertEquals(listOf("Ali"), names(last))
		assertEquals(3, last.body!!["totalItems"].asInt())
		assertEquals(2, last.body["totalPages"].asInt())
		assertTrue(names(page("?page=9")).isEmpty())
		assertEquals(listOf("Ali", "Laila", "Omar"), names(page("?sort=name")))
		assertEquals(listOf("Omar", "Laila"), names(page("?sort=name,desc&size=2")))
		assertEquals(listOf("Laila"), names(page("?search=LAILA hass")))
		assertEquals(3, names(page("?grade=PREP_1&search=")).size)
		assertTrue(names(page("?grade=SEC_1")).isEmpty())
		assertTrue(names(page("?search=%")).isEmpty(), "% is not a wildcard")
		for (sort in listOf("userId", "name,up", "name,asc,x", "", ",desc")) page("?sort=$sort").expect(400, "INVALID_SORT")
		// Filters never reach another user's children.
		assertTrue(names(request("GET", "/me/children?search=Omar&sort=name", token = user(Unique.phone()).access)).isEmpty())
		for (query in listOf("?page=-1", "?size=0", "?size=101")) page(query).expect(400, "INVALID_PAGE")
	}

	@Test
	fun `each role reaches only its own endpoints`() {
		val teacher = teacher().access
		// These come from CrudController, so this also checks that its access rule covers every endpoint.
		val child = mapOf("firstName" to "Omar", "lastName" to "Hassan", "grade" to "PREP_3", "schoolType" to "ARABIC")
		request("GET", "/me/children", token = teacher).expect(403)
		request("GET", "/me/children/$UNKNOWN", token = teacher).expect(403)
		request("POST", "/me/children", child, teacher).expect(403)
		request("PATCH", "/me/children/$UNKNOWN", mapOf("grade" to "SEC_1"), teacher).expect(403)
		request("DELETE", "/me/children/$UNKNOWN", token = teacher).expect(403)
		request("PATCH", "/me", mapOf("relation" to "FATHER"), teacher).expect(403)
		val parent = user(Unique.phone()).access
		request("PUT", "/me/subjects", mapOf("subjects" to listOf("MATH")), parent).expect(403)
		request("GET", "/me/children").expect(401)
		// Sign-up moved to the apps.
		assertFalse(api.call("POST", "/api/auth/register", emptyMap<String, String>()).status in 200..299)
	}

	private val iphone = mapOf("name" to " iPhone 17 ", "platform" to "IOS", "osVersion" to "19.1", "appVersion" to "1.4.0")
	private fun currentDevice(token: String) =
		request("GET", "/me/devices", token = token).expect(200).body!!.values().single { it["current"].asBoolean() }
	private fun mobileLogin(role: String?, password: String = ApiClient.PASSWORD, identifier: String = phone, device: Map<String, Any?>? = iphone) =
		request("POST", "/auth/login/mobile", mapOf("identifier" to identifier, "password" to password, "role" to role, "device" to device))

	@Test
	fun `teacher signs in to the teacher app only`() {
		teacher()
		val answer = mobileLogin("TEACHER").expect(200)
		val user = answer.body!!["user"]
		assertEquals("Mona Ibrahim", user["fullName"].asString())
		assertEquals("PENDING_APPROVAL", user["status"].asString())
		assertEquals(listOf("MATH", "PHYSICS"), user["subjects"].values().map { it.asString() })
		assertFalse(user.has("permissions"))
		assertFalse(user.has("managedCenterId"))
		request("GET", "/me", token = answer.access).expect(200)
		// The device is still known after the tokens are renewed.
		for (token in listOf(answer.access, refresh(answer.refresh).expect(200).access)) {
			val device = currentDevice(token)
			assertEquals(listOf("iPhone 17", "IOS", "19.1", "1.4.0"), listOf("name", "platform", "osVersion", "appVersion").map { device[it].asString() })
		}

		mobileLogin("USER").expect(403, "WRONG_APP")
		// Without the password, nobody learns which app the account is for.
		mobileLogin("USER", password = "wrong-pass-1").expect(401, "BAD_CREDENTIALS")
	}

	@Test
	fun `parent signs in to the parent app only`() {
		user()
		val answer = mobileLogin("USER").expect(200)
		assertEquals("USER", answer.body!!["user"]["roles"][0].asString())
		refresh(answer.body!!["tokens"]["refreshToken"].asString()).expect(200)
		mobileLogin("TEACHER").expect(403, "WRONG_APP")
	}

	/** The teacher and the user with this phone, with different passwords. */
	private fun both(): Pair<Reply, Reply> {
		val teacher = teacher()
		age()
		val user = request("POST", "/auth/register/user", form(code("SIGN_UP"), phone, "password" to "parent-pass-1")).expect(201)
		age()
		return teacher to user
	}

	@Test
	fun `one phone number has a teacher and a user, each with their own password`() {
		val (teacher, user) = both()
		assertNotEquals(teacher.userId, user.userId)
		assertEquals(teacher.userId, mobileLogin("TEACHER").expect(200).userId)
		assertEquals(user.userId, mobileLogin("USER", "parent-pass-1").expect(200).userId)
		// The password of one does not open the other.
		mobileLogin("TEACHER", "parent-pass-1").expect(401, "BAD_CREDENTIALS")
		mobileLogin("USER").expect(401, "BAD_CREDENTIALS")
		// Without an app, the password decides.
		assertEquals(teacher.userId, login().expect(200).userId)
		assertEquals(user.userId, login(password = "parent-pass-1").expect(200).userId)

		// Neither can be there twice, and nobody can become the other.
		for (role in listOf("TEACHER", "USER", "ADMIN")) api.createUser(role, phone = phone).expect(409, "PHONE_IN_USE")
		api.call("PUT", "/api/users/${user.userId}/roles", mapOf("roles" to listOf("TEACHER")), api.root()).expect(409, "PHONE_IN_USE")
		mobileLogin("USER", "parent-pass-1").expect(200)
		assertEquals(2, api.call("GET", "/api/users?search=${phone.drop(1)}", token = api.root()).expect(200).body!!["items"].size())
	}

	@Test
	fun `a code signs in to the account of the app that asked`() {
		val (teacher, user) = both()
		fun ask(role: String?): String {
			age()
			request("POST", "/auth/codes", mapOf("phone" to phone, "purpose" to "LOGIN", "role" to role)).expect(202)
			return sender.next().code
		}
		fun enter(code: String, role: String?) = request("POST", "/auth/login-with-code", mapOf("phone" to phone, "code" to code, "role" to role))
		assertEquals(teacher.userId, enter(ask("TEACHER"), "TEACHER").expect(200).userId)
		assertEquals(user.userId, enter(ask("USER"), "USER").expect(200).userId)
		assertEquals(teacher.userId, enter(ask(null), null).expect(200).userId)
		// It may have gone to the email of one account, so it does not open the other.
		db.update("delete from phone_codes where phone = ?", phone)
		val code = ask("USER")
		enter(code, "TEACHER").expect(400, "INVALID_CODE")
		enter(code, "USER").expect(200)
	}

	@Test
	fun `a forgotten password is changed in one account only`() {
		both()
		fun forgot(role: String) = mapOf("identifier" to phone, "role" to role)
		request("POST", "/auth/forgot-password", forgot("USER")).expect(202)
		val code = sender.next().code
		request("POST", "/auth/verify-reset-code", forgot("TEACHER") + ("code" to code)).expect(400, "INVALID_RESET_CODE")
		val token = request("POST", "/auth/verify-reset-code", forgot("USER") + ("code" to code)).expect(200).body!!["resetToken"].asString()
		request("POST", "/auth/reset-password", mapOf("resetToken" to token, "newPassword" to "parent-pass-2")).expect(200)
		mobileLogin("USER", "parent-pass-2").expect(200)
		mobileLogin("TEACHER").expect(200)
	}

	@Test
	fun `mobile login needs a role and a device and refuses other accounts`() {
		user()
		for (role in listOf(null, "ADMIN", "CENTER")) {
			val answer = mobileLogin(role).expect(400, "VALIDATION_FAILED")
			assertTrue(answer.body!!["errors"].has("role"), "$role")
		}
		val wrong = mapOf(
			"device" to null, "device.name" to iphone + ("name" to " "),
			"device.platform" to iphone + ("platform" to "WINDOWS"), "device.appVersion" to iphone + ("appVersion" to "1".repeat(51)),
		)
		for ((field, device) in wrong) {
			val answer = mobileLogin("USER", device = device).expect(400, "VALIDATION_FAILED")
			assertTrue(answer.body!!["errors"].has(field), "$field: ${answer.body}")
		}
		val android = currentDevice(mobileLogin("USER", device = mapOf("name" to "Samsung A54", "platform" to "ANDROID")).expect(200).access)
		assertEquals("ANDROID", android["platform"].asString())
		assertTrue(android["osVersion"].isNull)

		val admin = Unique.email()
		api.createUser("ADMIN", admin).expect(201)
		for (role in listOf("TEACHER", "USER")) mobileLogin(role, identifier = admin).expect(403, "WRONG_APP")

		db.update("update users set status = 'SUSPENDED' where phone = ?", phone)
		mobileLogin("USER").expect(403, "ACCOUNT_SUSPENDED")
	}
}
