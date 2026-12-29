package com.elmistr.backend.services.whatsapp

import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WhatsAppCodeSenderTests {
	private val builder = RestClient.builder()
	private val server = MockRestServiceServer.bindTo(builder).build()
	private val properties = WhatsAppProperties("123", "secret", "v26.0", "password_reset_code")

	@Test
	fun `sends the template in the format Meta documents`() {
		server.expect(requestTo("https://graph.facebook.com/v26.0/123/messages"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("Authorization", "Bearer secret"))
			.andExpect(
				content().json(
					"""{"messaging_product":"whatsapp","recipient_type":"individual","to":"+201012345678","type":"template",
					"template":{"name":"password_reset_code","language":{"code":"ar"},"components":[
					{"type":"body","parameters":[{"type":"text","text":"123456"}]},
					{"type":"button","sub_type":"url","index":"0","parameters":[{"type":"text","text":"123456"}]}]}}""",
				),
			)
			.andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))
		WhatsAppCodeSender(properties, builder.build()).send("+201012345678", "123456", "ar")
		server.verify()
	}

	@Test
	fun `a refusal is logged and not thrown`() {
		server.expect(requestTo("https://graph.facebook.com/v26.0/123/messages")).andRespond(withStatus(HttpStatus.BAD_REQUEST))
		WhatsAppCodeSender(properties, builder.build()).send("+201012345678", "123456", "en")
		server.verify()
	}

	@Test
	fun `is available only when configured or logging codes`() {
		val http = builder.build()
		assertTrue(WhatsAppCodeSender(properties, http).isAvailable)
		assertFalse(WhatsAppCodeSender(properties.copy(accessToken = ""), http).isAvailable)
		assertTrue(WhatsAppCodeSender(properties.copy(accessToken = "", logCodes = true), http).isAvailable)
	}

	@Test
	fun `invites with its own template and only when there is one`() {
		server.expect(requestTo("https://graph.facebook.com/v26.0/123/messages")).andExpect(
			content().json(
				"""{"messaging_product":"whatsapp","to":"+201012345678","type":"template","template":{"name":"invite","language":{"code":"en"},
				"components":[{"type":"body","parameters":[{"type":"text","text":"Mariam Adel"},{"type":"text","text":"Yara Hisham"}]}]}}""",
			),
		).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))
		val sender = WhatsAppCodeSender(properties.copy(invitationTemplate = "invite"), builder.build())
		assertTrue(sender.canInvite)
		sender.invite("+201012345678", "Mariam  Adel", "Yara\nHisham", "en")
		server.verify()
		assertFalse(WhatsAppCodeSender(properties, builder.build()).canInvite)
	}
}
