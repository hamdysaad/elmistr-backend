package com.elmistr.backend

import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.enums.OtpProvider
import com.elmistr.backend.repositories.CodeChannelRepository
import com.elmistr.backend.repositories.CodeProviderRepository
import com.elmistr.backend.services.codes.CodeDelivery
import com.elmistr.backend.services.codes.CodeProviderClient
import com.elmistr.backend.services.codes.CodeRecipient
import com.elmistr.backend.services.codes.MailProperties
import com.elmistr.backend.services.codes.OtpProperties
import com.elmistr.backend.services.codes.ProviderSettings
import com.elmistr.backend.services.codes.WhatsAppClient
import com.elmistr.backend.services.codes.WhatsAppProperties
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FakeSenderConfig::class)
class CodeProviderTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	@Autowired lateinit var sender: FakeSender
	@Autowired lateinit var providers: CodeProviderRepository
	@Autowired lateinit var channels: CodeChannelRepository
	@Autowired lateinit var settings: ProviderSettings
	@Autowired lateinit var whatsApp: WhatsAppClient

	private val api by lazy { ApiClient(mvc, json) }
	private val root by lazy { api.root() }
	private val path = "/api/code-providers"
	private val twilio = mapOf("accountSid" to "AC" + "a".repeat(32), "authToken" to "very-secret", "sender" to "Elmistr")
	private val smtp = mapOf("host" to "127.0.0.1", "port" to "1", "username" to "me", "password" to "very-secret", "fromEmail" to "codes@example.com")

	/** Other tests expect that nothing is set up. */
	@BeforeEach
	@AfterEach
	fun clean() {
		db.update("update code_providers set active = false, sort_order = 0, settings = '{}', secrets = '', last_sent_at = null, last_failed_at = null, last_error = null")
		listOf("WHATSAPP", "SMS", "EMAIL").forEachIndexed { index, it -> db.update("update code_channels set sort_order = ?, active = true where channel = ?", index + 1, it) }
	}

	private val misr = mapOf("clientId" to "a", "apiKey" to "b", "sender" to "Elmistr")
	private val onWhatsApp = mapOf("whatsAppSender" to "+14155550100", "whatsAppTemplateEn" to "HX" + "1".repeat(32))

	private fun list() = api.call("GET", path, token = root).expect(200).body!!
	private fun provider(type: String): JsonNode = list()["providers"].values().single { it["type"].asString() == type }
	private fun id(type: String) = provider(type)["id"].asString()
	private fun setUp(type: String, settings: Map<String, String>) = api.call("PATCH", "$path/${id(type)}", mapOf("settings" to settings), root)
	private fun status(type: String, active: Boolean) = api.call("PUT", "$path/${id(type)}/status", mapOf("active" to active), root)
	private fun turnOn(type: String, settings: Map<String, String>) {
		setUp(type, settings).expect(200)
		status(type, true).expect(200)
	}

	/** The providers that a channel uses. */
	private fun used(channel: String) = list()["channels"].values().single { it["channel"].asString() == channel }["providers"].values().map { it.asString() }
	private fun delivery(vararg clients: CodeProviderClient, mail: MailProperties = MailProperties()) =
		CodeDelivery(providers, channels, settings, OtpProperties(), WhatsAppProperties(apiVersion = "v1", template = "t"), mail, whatsApp, clients.toList())

	@Test
	fun `keeps the secrets encrypted and never sends them back`() {
		setUp("TWILIO", twilio).expect(200)
		assertEquals(setOf("accountSid", "sender"), provider("TWILIO")["settings"].propertyNames().toSet())
		assertFalse("very-secret" in list().toString())
		assertFalse("very-secret" in db.queryForMap("select settings, secrets from code_providers where type = 'TWILIO'").toString())

		// An empty secret keeps the saved one, and another replaces it.
		fun secret() = settings.secrets(providers.findAll().single { it.type == OtpProvider.TWILIO })!!["authToken"]
		setUp("TWILIO", mapOf("sender" to "Other", "authToken" to "")).expect(200)
		assertEquals("very-secret", secret())
		setUp("TWILIO", mapOf("authToken" to "changed")).expect(200)
		assertEquals("changed", secret())
		assertEquals("Other", provider("TWILIO")["settings"]["sender"].asString())
	}

	@Test
	fun `names the settings that are missing or wrong`() {
		val errors = setUp("TWILIO", mapOf("accountSid" to "wrong", "extra" to "x")).expect(400, "VALIDATION_FAILED").body!!["errors"]
		// Without a sender it could not send by any channel.
		assertEquals(setOf("settings.accountSid", "settings.authToken", "settings.extra", "settings.sender"), errors.propertyNames().toSet())
		assertEquals("is required", errors["settings.authToken"].asString())
		setUp("SMTP", smtp + ("port" to "70000")).expect(400, "VALIDATION_FAILED")
	}

	@Test
	fun `one provider serves every channel it is set up for`() {
		turnOn("TWILIO", twilio)
		assertEquals(listOf("SMS", "WHATSAPP"), provider("TWILIO")["channels"].values().map { it.asString() })
		assertEquals(listOf("SMS"), provider("TWILIO")["readyChannels"].values().map { it.asString() })
		assertEquals(emptyList(), used("WHATSAPP"))
		setUp("TWILIO", onWhatsApp).expect(200)
		assertEquals(listOf("TWILIO"), used("WHATSAPP"))
		assertEquals(listOf("TWILIO"), used("SMS"))

		val client = FakeClient(OtpProvider.TWILIO)
		val delivery = delivery(client)
		assertEquals(listOf(OtpChannel.WHATSAPP, OtpChannel.SMS), delivery.channels(emailToo = true))
		delivery.send(CodeRecipient("+201012345678"), "654321", "en")
		delivery.send(CodeRecipient("+201012345678"), "654321", "en", OtpChannel.SMS)
		assertEquals(listOf(OtpChannel.WHATSAPP, OtpChannel.SMS), client.channels)
	}

	@Test
	fun `a provider whose secrets cannot be read is not switched on`() {
		setUp("TWILIO", twilio).expect(200)
		// As after a change of JWT_SECRET.
		db.update("update code_providers set secrets = 'AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA' where type = 'TWILIO'")
		assertTrue(provider("TWILIO")["readyChannels"].isEmpty)
		status("TWILIO", true).expect(409, "CODE_PROVIDER_NOT_READY")
		turnOn("TWILIO", mapOf("authToken" to "new"))
	}

	@Test
	fun `changes the order of the channels`() {
		api.call("PUT", "$path/channels", mapOf("channels" to listOf("SMS", "EMAIL", "WHATSAPP")), root).expect(200)
		assertEquals(listOf("SMS", "EMAIL", "WHATSAPP"), list()["channels"].values().map { it["channel"].asString() })
		api.call("PUT", "$path/channels", mapOf("channels" to listOf("SMS", "SMS", "EMAIL")), root).expect(400, "INVALID_CHANNEL_ORDER")
	}

	@Test
	fun `the providers are tried in the order an admin gives`() {
		val misrClient = FakeClient(OtpProvider.SMS_MISR)
		val twilioClient = FakeClient(OtpProvider.TWILIO)
		val delivery = delivery(misrClient, twilioClient)
		turnOn("TWILIO", twilio)
		turnOn("SMS_MISR", misr)
		fun order(vararg types: String) = api.call("PUT", "$path/order", mapOf("providers" to types.map(::id)), root)
		fun send() = delivery.send(CodeRecipient("+201012345678"), "654321", "en")
		order("TWILIO", "SMS_MISR", "SMTP", "WHATSAPP_CLOUD").expect(200)
		assertEquals(listOf("TWILIO", "SMS_MISR"), used("SMS"))
		send()
		assertEquals(1 to 0, twilioClient.sent.size to misrClient.sent.size)
		order("SMS_MISR", "TWILIO", "SMTP", "WHATSAPP_CLOUD").expect(200)
		send()
		assertEquals(1 to 1, twilioClient.sent.size to misrClient.sent.size)
		// The next one takes over when the first fails.
		misrClient.broken = true
		send()
		assertEquals(2, twilioClient.sent.size)
		order("TWILIO").expect(400, "INVALID_PROVIDER_ORDER")
		order("TWILIO", "TWILIO", "SMTP", "WHATSAPP_CLOUD").expect(400, "INVALID_PROVIDER_ORDER")
	}

	@Test
	fun `admins look, super admins change, and nobody else sees anything`() {
		val email = Unique.email()
		api.createUser("ADMIN", email).expect(201)
		val admin = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
		api.call("GET", path, token = admin).expect(200)
		api.call("PATCH", "$path/${id("TWILIO")}", mapOf("settings" to twilio), admin).expect(403)
		for (role in listOf("CENTER", "TEACHER", "USER")) {
			val given = api.call("PUT", "/api/roles/$role/permissions", mapOf("permissions" to listOf("CODE_PROVIDER_READ")), root)
			given.expect(400, "PERMISSION_FOR_ADMINS")
		}
	}

	@Test
	fun `a test says why the provider refused`() {
		setUp("SMTP", smtp).expect(200)
		fun test(channel: String, to: String) = api.call("POST", "$path/${id("SMTP")}/test", mapOf("channel" to channel, "to" to to), root)
		test("EMAIL", "nobody").expect(400, "VALIDATION_FAILED")
		test("SMS", "+201012345678").expect(400, "CHANNEL_UNAVAILABLE")
		val result = test("EMAIL", "me@example.com").expect(200).body!!
		assertFalse(result["sent"].asBoolean())
		assertTrue(result["error"].asString().isNotBlank())
		assertFalse(provider("SMTP")["lastError"].isNull)
	}

	/** Records what it was asked to send, and refuses when [broken]. */
	private class FakeClient(override val type: OtpProvider, var broken: Boolean = false) : CodeProviderClient {
		val sent = mutableListOf<String>()
		val channels = mutableListOf<OtpChannel>()
		var usedSettings = emptyMap<String, String>()
		override fun send(settings: Map<String, String>, channel: OtpChannel, to: String, code: String, language: String) {
			check(!broken) { "refused $code" }
			sent += to
			channels += channel
			usedSettings = settings
		}
	}

	@Test
	fun `tries the next channel when one fails, and email only when allowed`() {
		val sms = FakeClient(OtpProvider.TWILIO)
		val mail = FakeClient(OtpProvider.SMTP)
		val delivery = delivery(sms, mail)
		assertFalse(delivery.canSend(emailToo = true))
		turnOn("SMTP", smtp)
		assertTrue(delivery.canSend(emailToo = true))
		assertFalse(delivery.canSend(emailToo = false))
		turnOn("TWILIO", twilio)
		assertTrue(delivery.canSend(emailToo = false))

		var emailed = 0
		fun send(email: String?, channel: OtpChannel? = null) = delivery.send(CodeRecipient("+201012345678", email), "654321", "en", channel) { emailed++ }
		send("me@example.com")
		assertEquals(listOf("+201012345678") to emptyList<String>(), sms.sent to mail.sent)
		assertEquals(0, emailed)

		sms.broken = true
		send("me@example.com")
		assertEquals(listOf("me@example.com"), mail.sent)
		assertEquals(1, emailed)
		assertEquals("refused ******", provider("TWILIO")["lastError"].asString())
		send(null)
		// A chosen channel is the only one used.
		send("me@example.com", OtpChannel.SMS)
		assertEquals(1, mail.sent.size)
		sms.broken = false
		send("me@example.com", OtpChannel.EMAIL)
		assertEquals(1 to 2, sms.sent.size to mail.sent.size)

		// A channel that is off is skipped, and the provider stays as it was.
		api.call("PUT", "$path/channels/SMS/status", mapOf("active" to false), root).expect(200)
		assertFalse(delivery.canSend(emailToo = false))
		assertTrue(provider("TWILIO")["active"].asBoolean())
		api.call("PUT", "$path/channels/SMS/status", mapOf("active" to true), root).expect(200)

		api.call("PUT", "$path/channels", mapOf("channels" to listOf("EMAIL", "SMS", "WHATSAPP")), root).expect(200)
		send("me@example.com")
		assertEquals(3, mail.sent.size)
	}

	@Test
	fun `uses the mail account of the server until an email provider is on`() {
		val mail = FakeClient(OtpProvider.SMTP)
		val delivery = delivery(mail, mail = MailProperties(host = "mail.example.com", username = "codes@example.com", password = "secret"))
		assertTrue(delivery.canSend(emailToo = true))
		assertFalse(delivery.canSend(emailToo = false))
		delivery.send(CodeRecipient("+201012345678", "me@example.com"), "654321", "en")
		assertEquals("codes@example.com", mail.usedSettings["fromEmail"])
		turnOn("SMTP", smtp)
		delivery.send(CodeRecipient("+201012345678", "me@example.com"), "654321", "en")
		assertEquals("127.0.0.1", mail.usedSettings["host"])
	}

	@Test
	fun `an app sees the channels and can choose one`() {
		fun offered(purpose: String) = api.call("GET", "/api/auth/codes/channels?purpose=$purpose").expect(200).body!!.values().map { it.asString() }
		assertEquals(listOf("WHATSAPP", "EMAIL"), offered("RESET_PASSWORD"))
		assertEquals(listOf("WHATSAPP"), offered("SIGN_UP"))

		sender.clear()
		fun send(channel: String?) = api.call("POST", "/api/auth/codes", mapOf("phone" to Unique.phone(), "purpose" to "SIGN_UP", "channel" to channel))
		send(null).expect(202)
		assertNull(sender.next().channel)
		send("WHATSAPP").expect(202)
		assertEquals(OtpChannel.WHATSAPP, sender.next().channel)
		// A code to sign up has to prove the phone number.
		send("EMAIL").expect(400, "CHANNEL_UNAVAILABLE")

		val email = Unique.email()
		api.createUser("USER", email).expect(201)
		api.call("POST", "/api/auth/forgot-password", mapOf("identifier" to email, "channel" to "EMAIL")).expect(202)
		assertEquals(OtpChannel.EMAIL, sender.next().channel)
		// The same answer for an account that does not exist.
		listOf(email, "nobody@test.local").forEach {
			api.call("POST", "/api/auth/forgot-password", mapOf("identifier" to it, "channel" to "SMS")).expect(400, "CHANNEL_UNAVAILABLE")
		}
	}

	@Test
	fun `a code that went to an email address does not prove the phone number`() {
		val email = Unique.email()
		val phone = Unique.phone()
		api.createUser("USER", email, phone).expect(201)
		sender.clear()
		sender.byEmail = true
		try {
			api.call("POST", "/api/auth/codes", mapOf("phone" to phone, "purpose" to "LOGIN")).expect(202)
			val sent = sender.next()
			assertEquals(email, sent.email)
			val user = api.call("POST", "/api/auth/login-with-code", mapOf("phone" to phone, "code" to sent.code)).expect(200).body!!["user"]
			assertFalse(user["phoneVerified"].asBoolean())
		} finally {
			sender.byEmail = false
		}
		// A code to sign up never goes to an email address.
		api.call("POST", "/api/auth/codes", mapOf("phone" to Unique.phone(), "purpose" to "SIGN_UP")).expect(202)
		assertNull(sender.next().email)
	}
}
