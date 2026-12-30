package com.elmistr.backend.services.codes

import com.elmistr.backend.enums.OtpChannel
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.context.support.ResourceBundleMessageSource
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.mail.javamail.JavaMailSenderImpl
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException
import java.util.Base64
import kotlin.test.assertEquals
import tools.jackson.databind.json.JsonMapper

/** What each provider is sent. */
class CodeProviderClientTests {
	private val builder = RestClient.builder()
	private val server = MockRestServiceServer.bindTo(builder).build()
	private val texts = CodeTexts(ResourceBundleMessageSource().apply { setBasename("messages"); setDefaultEncoding("UTF-8"); setFallbackToSystemLocale(false) })
	private val phone = "+201012345678"

	private val whatsApp by lazy { WhatsAppClient(WhatsAppProperties(apiVersion = "v26.0", template = "unused"), builder.build()) }
	private val meta = mapOf("phoneNumberId" to "123", "accessToken" to "secret", "template" to "login_code", "invitationTemplate" to "invite")

	@Test
	fun `WhatsApp gets the template with the code twice`() {
		server.expect(requestTo("https://graph.facebook.com/v26.0/123/messages"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("Authorization", "Bearer secret"))
			.andExpect(
				content().json(
					"""{"messaging_product":"whatsapp","recipient_type":"individual","to":"+201012345678","type":"template",
					"template":{"name":"login_code","language":{"code":"ar"},"components":[
					{"type":"body","parameters":[{"type":"text","text":"123456"}]},
					{"type":"button","sub_type":"url","index":"0","parameters":[{"type":"text","text":"123456"}]}]}}""",
				),
			)
			.andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))
		whatsApp.send(meta, OtpChannel.WHATSAPP, phone, "123456", "ar")
		server.verify()
	}

	@Test
	fun `WhatsApp invites with its own template`() {
		server.expect(requestTo("https://graph.facebook.com/v26.0/123/messages")).andExpect(
			content().json(
				"""{"messaging_product":"whatsapp","to":"+201012345678","type":"template","template":{"name":"invite","language":{"code":"en"},
				"components":[{"type":"body","parameters":[{"type":"text","text":"Mariam Adel"},{"type":"text","text":"Yara Hisham"}]}]}}""",
			),
		).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))
		whatsApp.invite(meta, phone, "Mariam  Adel", "Yara\nHisham", "en")
		server.verify()
	}

	@Test
	fun `SMS Misr gets the code and the template of the language`() {
		server.expect(requestTo("https://api.smsmisr.com/api/v2/otp"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("X-Client-Id", "acc-1"))
			.andExpect(header("Authorization", "Bearer key-1"))
			.andExpect { checkNotNull(it.headers.getFirst("Idempotency-Key")).let(java.util.UUID::fromString) }
			.andExpect(content().json("""{"sender":"Elmistr","to":"+201012345678","templateCode":"sys-ar","code":"012345"}"""))
			.andRespond(withStatus(HttpStatus.ACCEPTED))
		SmsMisrClient(builder.build()).send(mapOf("clientId" to "acc-1", "apiKey" to "key-1", "sender" to "Elmistr"), OtpChannel.SMS, phone, "012345", "ar")
		server.verify()
	}

	@Test
	fun `Twilio gets the text, from a sender or a messaging service`() {
		val account = "AC" + "0".repeat(32)
		val service = "MG" + "0".repeat(32)
		for ((sender, field) in listOf("Elmistr" to "From", service to "MessagingServiceSid")) {
			server.reset()
			server.expect(requestTo("https://api.twilio.com/2010-04-01/Accounts/$account/Messages.json"))
				.andExpect(header("Authorization", "Basic " + Base64.getEncoder().encodeToString("$account:token".toByteArray())))
				.andExpect(
					content().formData(
						LinkedMultiValueMap<String, String>().apply {
							add("To", phone)
							add(field, sender)
							add("Body", "123456 is your Elmistr code. Do not share it.")
						},
					),
				)
				.andRespond(withStatus(HttpStatus.CREATED))
			TwilioClient(builder.build(), texts, JsonMapper()).send(mapOf("accountSid" to account, "authToken" to "token", "sender" to sender), OtpChannel.SMS, phone, "123456", "en")
			server.verify()
		}
	}

	@Test
	fun `Twilio also sends by WhatsApp, with a template of the language`() {
		val account = "AC" + "0".repeat(32)
		val english = "HX" + "1".repeat(32)
		val arabic = "HX" + "2".repeat(32)
		val settings = mapOf("accountSid" to account, "authToken" to "token", "whatsAppSender" to "+14155550100", "whatsAppTemplateEn" to english)
		for ((given, language, template) in listOf(Triple(settings, "ar", english), Triple(settings + ("whatsAppTemplateAr" to arabic), "ar", arabic))) {
			server.reset()
			server.expect(requestTo("https://api.twilio.com/2010-04-01/Accounts/$account/Messages.json"))
				.andExpect(
					content().formData(
						LinkedMultiValueMap<String, String>().apply {
							add("To", "whatsapp:$phone")
							add("From", "whatsapp:+14155550100")
							add("ContentSid", template)
							add("ContentVariables", """{"1":"012345"}""")
						},
					),
				)
				.andRespond(withStatus(HttpStatus.CREATED))
			TwilioClient(builder.build(), texts, JsonMapper()).send(given, OtpChannel.WHATSAPP, phone, "012345", language)
			server.verify()
		}
	}

	@Test
	fun `a refusal is an exception`() {
		server.expect(requestTo("https://api.smsmisr.com/api/v2/otp")).andRespond(withStatus(HttpStatus.UNAUTHORIZED))
		assertThrows<RestClientResponseException> {
			SmsMisrClient(builder.build()).send(mapOf("clientId" to "a", "apiKey" to "b", "sender" to "c"), OtpChannel.SMS, phone, "123456", "en")
		}
	}

	@Test
	fun `an email connection is always encrypted`() {
		val settings = mapOf("host" to "mail.example.com", "port" to "587", "username" to "me", "password" to "secret", "fromEmail" to "codes@example.com")
		val email = EmailClient(texts)
		val startTls = email.connect(settings) as JavaMailSenderImpl
		assertEquals("true", startTls.javaMailProperties["mail.smtp.starttls.required"])
		val implicit = email.connect(settings + ("port" to "465")) as JavaMailSenderImpl
		assertEquals("true", implicit.javaMailProperties["mail.smtp.ssl.enable"])
	}
}
