package com.elmistr.backend

import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.enums.OtpProvider
import com.elmistr.backend.services.CodeProviderService
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a new database has, so it needs its own. */
@SpringBootTest(properties = ["spring.datasource.url=jdbc:h2:mem:seed;MODE=MySQL;DB_CLOSE_DELAY=-1"])
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CodeProviderSeedTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	@Autowired lateinit var service: CodeProviderService

	@Test
	fun `every channel and provider is there, and a provider is switched on once its keys are entered`() {
		val api = ApiClient(mvc, json)
		val root = api.root()
		val body = api.call("GET", "/api/code-providers", token = root).expect(200).body!!
		assertEquals(OtpChannel.entries.map { it.name }, body["channels"].values().map { it["channel"].asString() })
		assertTrue(body["channels"].values().all { it["active"].asBoolean() })
		val providers = body["channels"].values().flatMap { it["providers"].values() }
		assertEquals(OtpProvider.entries.map { it.name }, providers.map { it["type"].asString() })
		assertTrue(providers.all { !it["active"].asBoolean() && !it["ready"].asBoolean() })

		val email = "/api/code-providers/${providers.single { it["type"].asString() == "SMTP" }["id"].asString()}"
		api.call("PUT", "$email/status", mapOf("active" to true), root).expect(409, "CODE_PROVIDER_NOT_READY")
		api.call("PATCH", email, mapOf("settings" to mapOf("password" to "secret")), root).expect(200)
		assertTrue(api.call("PUT", "$email/status", mapOf("active" to true), root).expect(200).body!!["active"].asBoolean())

		// As if the code had just got a new provider.
		db.update("delete from code_providers where type = 'TWILIO'")
		service.addMissing()
		service.addMissing()
		val after = api.call("GET", "/api/code-providers", token = root).expect(200).body!!["channels"].values().flatMap { it["providers"].values() }
		assertEquals(OtpProvider.entries.map { it.name }, after.map { it["type"].asString() })
	}
}
