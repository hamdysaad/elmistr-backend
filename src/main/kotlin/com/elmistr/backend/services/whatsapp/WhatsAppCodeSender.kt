package com.elmistr.backend.services.whatsapp

import org.slf4j.LoggerFactory
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException

@ConfigurationProperties("app.whatsapp")
data class WhatsAppProperties(
	val phoneNumberId: String = "",
	val accessToken: String = "",
	val apiVersion: String,
	val template: String,
	/** Development only: writes codes to the log instead of sending them. */
	val logCodes: Boolean = false,
)

/** Delivers one-time codes. An interface so tests can receive them. */
interface CodeSender {
	val isAvailable: Boolean
	fun send(phone: String, code: String, language: String)
}

/**
 * Sends codes with Meta's WhatsApp Cloud API. Codes must use an approved *authentication template*: WhatsApp
 * delivers ordinary text only to people who wrote to the business in the last 24 hours.
 */
@Component
class WhatsAppCodeSender(private val properties: WhatsAppProperties, private val http: RestClient) : CodeSender {
	private val log = LoggerFactory.getLogger(javaClass)

	override val isAvailable: Boolean
		get() = properties.logCodes || (properties.phoneNumberId.isNotBlank() && properties.accessToken.isNotBlank())

	override fun send(phone: String, code: String, language: String) {
		if (properties.logCodes) {
			log.warn("WHATSAPP_LOG_CODES is on, so nothing was sent. Code for {}: {}", phone, code)
			return
		}
		val masked = "***" + phone.takeLast(3)
		try {
			http.post()
				.uri("https://graph.facebook.com/{version}/{id}/messages", properties.apiVersion, properties.phoneNumberId)
				.headers { it.setBearerAuth(properties.accessToken) }
				.contentType(MediaType.APPLICATION_JSON)
				.body(message(phone, code, language))
				.retrieve().toBodilessEntity()
			log.info("WhatsApp code sent to {}", masked)
		} catch (ex: RestClientResponseException) {
			log.error("WhatsApp refused the code for {}: {} {}", masked, ex.statusCode, ex.responseBodyAsString)
		} catch (ex: RestClientException) {
			log.error("WhatsApp could not be reached to send the code for {}", masked, ex)
		}
	}

	/** Meta requires the code twice: once in the text and once for the "copy code" button. */
	private fun message(phone: String, code: String, language: String): Map<String, Any> {
		val parameters = listOf(mapOf("type" to "text", "text" to code))
		return mapOf(
			"messaging_product" to "whatsapp",
			"recipient_type" to "individual",
			"to" to phone,
			"type" to "template",
			"template" to mapOf(
				"name" to properties.template,
				"language" to mapOf("code" to language),
				"components" to listOf(
					mapOf("type" to "body", "parameters" to parameters),
					mapOf("type" to "button", "sub_type" to "url", "index" to "0", "parameters" to parameters),
				),
			),
		)
	}
}
