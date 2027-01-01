package com.elmistr.backend

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Staying signed in: each token works once, apart from a few seconds in which its answer may have been lost. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RefreshTokenTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate

	private val api by lazy { ApiClient(mvc, json) }

	private fun signIn(email: String) = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200)
	private fun newUser() = Unique.email().also { api.createUser("USER", it).expect(201) }
	private fun refresh(token: String) = api.call("POST", "/api/auth/refresh", mapOf("refreshToken" to token))
	private fun devices(reply: Reply) = api.call("GET", "/api/me/devices", token = reply.access).expect(200).body!!.size()

	/** As if all tokens were used [seconds] earlier. */
	private fun age(seconds: Long) {
		db.query("select id, used_at from refresh_tokens where used_at is not null", { row, _ -> row.getString("id") to row.getObject("used_at", LocalDateTime::class.java) })
			.forEach { (id, at) -> db.update("update refresh_tokens set used_at = ? where id = ?", at.minusSeconds(seconds), id) }
	}

	@Test
	fun `a token whose answer was lost works again for a few seconds`() {
		val first = signIn(newUser())
		val lost = refresh(first.refresh).expect(200)
		val second = refresh(first.refresh).expect(200)
		assertEquals(3, setOf(first.refresh, lost.refresh, second.refresh).size)
		api.call("GET", "/api/me", token = second.access).expect(200)
		assertEquals(1, devices(second), "still one device")
		refresh(second.refresh).expect(200)
	}

	@Test
	fun `later, reusing a token ends every session`() {
		val email = newUser()
		val elsewhere = signIn(email)
		val first = signIn(email)
		val second = refresh(first.refresh).expect(200)
		assertNotEquals(first.refresh, second.refresh)
		age(31)
		refresh(first.refresh).expect(401, "INVALID_REFRESH_TOKEN")
		refresh(second.refresh).expect(401, "INVALID_REFRESH_TOKEN")
		refresh(elsewhere.refresh).expect(401, "INVALID_REFRESH_TOKEN")
	}

	@Test
	fun `no token works after signing out, also not one that was just used`() {
		val email = newUser()
		val other = signIn(email)
		val first = signIn(email)
		val lost = refresh(first.refresh).expect(200)
		val second = refresh(first.refresh).expect(200)
		api.call("POST", "/api/auth/logout", mapOf("refreshToken" to second.refresh)).expect(200)
		assertEquals(1, devices(other), "the lost token still counted as a device")
		refresh(first.refresh).expect(401, "INVALID_REFRESH_TOKEN")
		// The one before was refused, which ends everything of this user.
		for (token in listOf(lost.refresh, second.refresh)) refresh(token).expect(401, "INVALID_REFRESH_TOKEN")
	}

	@Test
	fun `a new password ends a token that was just used elsewhere`() {
		val email = newUser()
		val phone = signIn(email)
		refresh(phone.refresh).expect(200)
		val here = signIn(email)
		api.call("PUT", "/api/me/password", mapOf("currentPassword" to ApiClient.PASSWORD, "newPassword" to "new-password-2", "logOutOtherDevices" to true), here.access).expect(200)
		refresh(phone.refresh).expect(401, "INVALID_REFRESH_TOKEN")
	}
}
