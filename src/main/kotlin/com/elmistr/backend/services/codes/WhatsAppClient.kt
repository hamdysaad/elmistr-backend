package com.elmistr.backend.services.codes

import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.enums.OtpProvider
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient

/**
 * Meta's WhatsApp Cloud API. Codes must use an approved *authentication template*: WhatsApp delivers ordinary text only
 * to people who wrote to the business in the last 24 hours.
 */
@Component
class WhatsAppClient(private val properties: WhatsAppProperties, private val http: RestClient) : CodeProviderClient {
	override val type = OtpProvider.WHATSAPP_CLOUD

	override fun send(settings: Map<String, String>, channel: OtpChannel, to: String, code: String, language: String) {
		// Meta requires the code twice: once in the text and once for the "copy code" button.
		val parameters = texts(code)
		post(
			settings, to, settings.getValue("template"), language,
			mapOf("type" to "body", "parameters" to parameters),
			mapOf("type" to "button", "sub_type" to "url", "index" to "0", "parameters" to parameters),
		)
	}

	/** The template has two parameters: the name of the teacher and the name of the student. */
	fun invite(settings: Map<String, String>, to: String, teacher: String, student: String, language: String) {
		// Meta refuses line breaks and long spaces in a parameter.
		val parameters = texts(*listOf(teacher, student).map { it.replace(Regex("\\s+"), " ") }.toTypedArray())
		post(settings, to, settings.getValue("invitationTemplate"), language, mapOf("type" to "body", "parameters" to parameters))
	}

	private fun post(settings: Map<String, String>, to: String, template: String, language: String, vararg components: Map<String, Any>) {
		http.post()
			.uri("https://graph.facebook.com/{version}/{id}/messages", properties.apiVersion, settings.getValue("phoneNumberId"))
			.headers { it.setBearerAuth(settings.getValue("accessToken")) }
			.contentType(MediaType.APPLICATION_JSON)
			.body(
				mapOf(
					"messaging_product" to "whatsapp",
					"recipient_type" to "individual",
					"to" to to,
					"type" to "template",
					"template" to mapOf("name" to template, "language" to mapOf("code" to language), "components" to components.toList()),
				),
			)
			.retrieve().toBodilessEntity()
	}

	private fun texts(vararg values: String) = values.map { mapOf("type" to "text", "text" to it) }
}
