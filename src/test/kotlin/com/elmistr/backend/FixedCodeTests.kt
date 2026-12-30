package com.elmistr.backend

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals

/** With OTP_FIXED_CODE, as on a development server that sends nothing. */
@SpringBootTest(properties = ["app.otp.fixed-code=000000"])
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FixedCodeTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper

	private val api by lazy { ApiClient(mvc, json) }

	@Test
	fun `the fixed code signs up, signs in and resets a password`() {
		val phone = Unique.phone()
		api.call("POST", "/api/auth/codes", mapOf("phone" to phone, "purpose" to "SIGN_UP")).expect(202)
		val signUp = mapOf("firstName" to "Sara", "lastName" to "Nabil", "phone" to phone, "password" to "first-pass-1", "acceptTerms" to true)
		api.call("POST", "/api/auth/register/user", signUp + ("code" to "111111")).expect(400)
		api.call("POST", "/api/auth/register/user", signUp + ("code" to "000000")).expect(201)

		api.call("POST", "/api/auth/codes", mapOf("phone" to phone, "purpose" to "LOGIN")).let { assertEquals(429, it.status) }
		api.call("POST", "/api/auth/forgot-password", mapOf("identifier" to phone)).expect(202)
		api.call("POST", "/api/auth/verify-reset-code", mapOf("identifier" to phone, "code" to "000000")).expect(200)
	}

	@Test
	fun `the fixed code does not open the account of an admin`() {
		val phone = Unique.phone()
		api.createUser("ADMIN", Unique.email(), phone, "admin-pass-1").expect(201)
		api.call("POST", "/api/auth/codes", mapOf("phone" to phone, "purpose" to "LOGIN")).expect(202)
		api.call("POST", "/api/auth/login-with-code", mapOf("phone" to phone, "code" to "000000")).expect(400)
		api.call("POST", "/api/auth/forgot-password", mapOf("identifier" to phone)).expect(202)
		api.call("POST", "/api/auth/verify-reset-code", mapOf("identifier" to phone, "code" to "000000")).expect(400)
	}
}
