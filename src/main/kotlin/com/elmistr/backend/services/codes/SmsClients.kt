package com.elmistr.backend.services.codes

import com.elmistr.backend.enums.OtpProvider
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import java.util.UUID

/** SMS Misr's API for codes, version 2. The text is a template of SMS Misr, so only the code is sent. */
@Component
class SmsMisrClient(private val http: RestClient) : CodeProviderClient {
	override val type = OtpProvider.SMS_MISR

	override fun send(settings: Map<String, String>, to: String, code: String, language: String) {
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

@Component
class TwilioClient(private val http: RestClient, private val texts: CodeTexts) : CodeProviderClient {
	override val type = OtpProvider.TWILIO

	override fun send(settings: Map<String, String>, to: String, code: String, language: String) {
		val account = settings.getValue("accountSid")
		val sender = settings.getValue("sender")
		val form = LinkedMultiValueMap<String, String>().apply {
			add("To", to)
			add(if (MESSAGING_SERVICE.matches(sender)) "MessagingServiceSid" else "From", sender)
			add("Body", texts.sms(code, language))
		}
		http.post()
			.uri("https://api.twilio.com/2010-04-01/Accounts/{account}/Messages.json", account)
			.headers { it.setBasicAuth(account, settings.getValue("authToken")) }
			.contentType(MediaType.APPLICATION_FORM_URLENCODED)
			.body(form)
			.retrieve().toBodilessEntity()
	}

	private companion object {
		val MESSAGING_SERVICE = Regex("MG[0-9a-fA-F]{32}")
	}
}
