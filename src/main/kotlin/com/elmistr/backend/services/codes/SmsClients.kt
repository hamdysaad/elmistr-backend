package com.elmistr.backend.services.codes

import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.enums.OtpProvider
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import java.util.UUID
import tools.jackson.databind.json.JsonMapper

/** SMS Misr's API for codes, version 2. The text is a template of SMS Misr, so only the code is sent. */
@Component
class SmsMisrClient(private val http: RestClient) : CodeProviderClient {
	override val type = OtpProvider.SMS_MISR

	override fun send(settings: Map<String, String>, channel: OtpChannel, to: String, code: String, language: String) {
		val template = if (language == "ar") settings["templateAr"] ?: "sys-ar" else settings["templateEn"] ?: "sys-en"
		http.post()
			.uri("https://api.smsmisr.com/api/v2/otp")
			.header("X-Client-Id", settings.getValue("clientId"))
			.header("Idempotency-Key", UUID.randomUUID().toString())
			.headers { it.setBearerAuth(settings.getValue("apiKey")) }
			.contentType(MediaType.APPLICATION_JSON)
			.body(mapOf("sender" to settings.getValue("sender"), "to" to to, "templateCode" to template, "code" to code))
			.retrieve().toBodilessEntity()
	}
}

/** Sends SMS, and WhatsApp messages with an approved template. */
@Component
class TwilioClient(private val http: RestClient, private val texts: CodeTexts, private val json: JsonMapper) : CodeProviderClient {
	override val type = OtpProvider.TWILIO

	override fun send(settings: Map<String, String>, channel: OtpChannel, to: String, code: String, language: String) {
		val account = settings.getValue("accountSid")
		val message = if (channel == OtpChannel.WHATSAPP) whatsApp(settings, to, code, language) else sms(settings, to, code, language)
		http.post()
			.uri("https://api.twilio.com/2010-04-01/Accounts/{account}/Messages.json", account)
			.headers { it.setBasicAuth(account, settings.getValue("authToken")) }
			.contentType(MediaType.APPLICATION_FORM_URLENCODED)
			.body(LinkedMultiValueMap<String, String>().apply { setAll(message) })
			.retrieve().toBodilessEntity()
	}

	private fun sms(settings: Map<String, String>, to: String, code: String, language: String): Map<String, String> {
		val sender = settings.getValue("sender")
		return mapOf("To" to to, (if (MESSAGING_SERVICE.matches(sender)) "MessagingServiceSid" else "From") to sender, "Body" to texts.sms(code, language))
	}

	private fun whatsApp(settings: Map<String, String>, to: String, code: String, language: String): Map<String, String> {
		val english = settings.getValue("whatsAppTemplateEn")
		return mapOf(
			"To" to "whatsapp:$to",
			"From" to "whatsapp:${settings.getValue("whatsAppSender")}",
			"ContentSid" to if (language == "ar") settings["whatsAppTemplateAr"] ?: english else english,
			"ContentVariables" to json.writeValueAsString(mapOf("1" to code)),
		)
	}

	private companion object {
		val MESSAGING_SERVICE = Regex("MG[0-9a-fA-F]{32}")
	}
}
