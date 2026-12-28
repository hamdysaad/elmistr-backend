package com.elmistr.backend

import com.elmistr.backend.services.whatsapp.CodeSender
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PasswordResetTests {
	data class Sent(val phone: String, val code: String, val language: String)

	class FakeSender : CodeSender {
		val sent = LinkedBlockingQueue<Sent>()
		override var isAvailable = true
		override fun send(phone: String, code: String, language: String) { sent.add(Sent(phone, code, language)) }
	}

	@TestConfiguration
	class Config {
		@Bean @Primary fun fakeSender() = FakeSender()
	}

	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var sender: FakeSender
	@Autowired lateinit var db: JdbcTemplate

	private val number = counter.incrementAndGet()
	private val email = "reset$number@test.local"
	private val phone = "+2015000000%02d".format(number)

	@BeforeEach
	fun reset() {
		sender.sent.clear()
		sender.isAvailable = true
	}

	private fun post(path: String, body: Map<String, Any?>, language: String = "en"): Pair<Int, JsonNode?> {
		val response = mvc.perform(
			request(HttpMethod.POST, "/api/auth/$path").contentType(MediaType.APPLICATION_JSON)
				.header("Accept-Language", language).content(json.writeValueAsString(body)),
		).andReturn().response
		val text = response.getContentAsString(Charsets.UTF_8)
		return response.status to if (text.isBlank()) null else json.readTree(text)
	}

	private fun expect(status: Int, reply: Pair<Int, JsonNode?>, code: String? = null): JsonNode? {
		assertEquals(status, reply.first, "${reply.second}")
		if (code != null) assertEquals(code, reply.second!!["code"].asString())
		return reply.second
	}

	private fun register(phone: String? = this.phone) = expect(
		201, post("register", mapOf("fullName" to "Reset Me", "email" to email, "phone" to phone, "password" to "old-password", "role" to "STUDENT")),
	)!!

	private fun ask(identifier: String = email, language: String = "en") = expect(202, post("forgot-password", mapOf("identifier" to identifier), language))!!
	private fun received(): Sent = assertNotNull(sender.sent.poll(3, TimeUnit.SECONDS), "no code was sent")
	private fun assertNothingSent() = assertNull(sender.sent.poll(300, TimeUnit.MILLISECONDS))
	private fun verify(code: String, identifier: String = email) = post("verify-reset-code", mapOf("identifier" to identifier, "code" to code))
	private fun setPassword(token: String, password: String = "new-password") = post("reset-password", mapOf("resetToken" to token, "newPassword" to password))
	private fun login(password: String) = post("login", mapOf("identifier" to email, "password" to password))
	private fun wrong(code: String) = if (code == "000000") "000001" else "000000"

	/** Moves this user's codes into the past. */
	private fun age(minutes: Int) = db.update(
		"""update password_resets set created_at = dateadd('MINUTE', ?, created_at), expires_at = dateadd('MINUTE', ?, expires_at)
		   where user_id = (select id from users where email = ?)""", -minutes, -minutes, email,
	)

	@Test
	fun `resets a password with the code sent to the phone`() {
		val refresh = register()["tokens"]["refreshToken"].asString()
		ask(language = "ar")
		val sent = received()
		assertEquals(phone, sent.phone)
		assertEquals("ar", sent.language)
		assertTrue(Regex("[0-9]{6}").matches(sent.code))

		// Identified by phone this time, with Arabic digits.
		val arabicDigits = sent.code.map { '\u0660' + (it - '0') }.joinToString("")
		val token = expect(200, verify(arabicDigits, phone))!!["resetToken"].asString()
		expect(400, setPassword(token, "short"), "VALIDATION_FAILED")
		expect(204, setPassword(token))

		expect(401, login("old-password"))
		assertTrue(expect(200, login("new-password"))!!["user"]["phoneVerified"].asBoolean())
		expect(401, post("refresh", mapOf("refreshToken" to refresh)))
		expect(400, setPassword(token, "again-password"), "INVALID_RESET_TOKEN")
		expect(400, verify(sent.code), "INVALID_RESET_CODE")
	}

	@Test
	fun `gives the same answer when no code can be sent`() {
		register(phone = null)
		val answers = listOf(ask("nobody@test.local"), ask("+201599999999"), ask("not an account"), ask(email))
		assertEquals(1, answers.toSet().size)
		assertNothingSent()
		expect(400, verify("123456", "nobody@test.local"), "INVALID_RESET_CODE")
	}

	@Test
	fun `five wrong guesses cancel the code`() {
		register()
		ask()
		val code = received().code
		repeat(5) { expect(400, verify(wrong(code)), "INVALID_RESET_CODE") }
		expect(400, verify(code), "INVALID_RESET_CODE")
	}

	@Test
	fun `limits how often codes are sent`() {
		register()
		repeat(5) {
			ask()
			received()
			ask()
			assertNothingSent()
			age(minutes = 2)
		}
		ask()
		assertNothingSent()
		age(minutes = 60)
		ask()
		received()
	}

	@Test
	fun `only the latest unexpired code works`() {
		register()
		ask()
		val first = received().code
		age(minutes = 2)
		ask()
		val second = received().code
		if (first != second) expect(400, verify(first), "INVALID_RESET_CODE")
		age(minutes = 11)
		expect(400, verify(second), "INVALID_RESET_CODE")
	}

	@Test
	fun `a changed phone or suspended account stops a reset`() {
		register()
		ask()
		val token = expect(200, verify(received().code))!!["resetToken"].asString()
		db.update("update users set phone = null where email = ?", email)
		expect(400, setPassword(token), "INVALID_RESET_TOKEN")
		db.update("update users set phone = ?, status = 'SUSPENDED' where email = ?", phone, email)
		expect(400, setPassword(token), "INVALID_RESET_TOKEN")
		age(minutes = 2)
		ask()
		assertNothingSent()
	}

	@Test
	fun `says so when WhatsApp is not set up`() {
		sender.isAvailable = false
		expect(503, post("forgot-password", mapOf("identifier" to email)), "RESET_UNAVAILABLE")
	}

	companion object {
		val counter = AtomicInteger()
	}
}
