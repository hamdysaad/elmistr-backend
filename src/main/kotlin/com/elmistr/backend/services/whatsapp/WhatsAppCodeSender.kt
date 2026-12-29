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
	/** For parents whose child a teacher added. Empty switches invitations off. */
	val invitationTemplate: String = "",
)

/** Delivers one-time codes. An interface so tests can receive them. */
interface CodeSender {
	val isAvailable: Boolean
	fun send(phone: String, code: String, language: String)
}

/** Invites parents to the app. An interface so tests can receive the invitations. */
interface InvitationSender {
	val canInvite: Boolean
	fun invite(phone: String, teacher: String, student: String, language: String)
}

/**
 * Sends codes with Meta's WhatsApp Cloud API. Codes must use an approved *authentication template*: WhatsApp
 * delivers ordinary text only to people who wrote to the business in the last 24 hours.
 */
@Component
class WhatsAppCodeSender(private val properties: WhatsAppProperties, private val http: RestClient) : CodeSender, InvitationSender {
	private val log = LoggerFactory.getLogger(javaClass)

	override val isAvailable: Boolean
		get() = properties.logCodes || (properties.phoneNumberId.isNotBlank() && properties.accessToken.isNotBlank())

	override fun send(phone: String, code: String, language: String) {
		if (properties.logCodes) {
			log.warn("WHATSAPP_LOG_CODES is on, so nothing was sent. Code for {}: {}", phone, code)
			return
		}
		// Meta requires the code twice: once in the text and once for the "copy code" button.
		val parameters = texts(code)
		post(
			phone, "code",
			template(
				phone, properties.template, language,
				mapOf("type" to "body", "parameters" to parameters),
				mapOf("type" to "button", "sub_type" to "url", "index" to "0", "parameters" to parameters),
			),
		)
	}

	override val canInvite: Boolean
		get() = properties.invitationTemplate.isNotBlank() && isAvailable

	/** The template has two parameters: the name of the teacher and the name of the student. */
	override fun invite(phone: String, teacher: String, student: String, language: String) {
		if (properties.logCodes) {
			log.warn("WHATSAPP_LOG_CODES is on, so nothing was sent. Invitation for {}: {} added {}", phone, teacher, student)
			return
		}
		// Meta refuses line breaks and long spaces in a parameter.
		val parameters = texts(*listOf(teacher, student).map { it.replace(Regex("\\s+"), " ") }.toTypedArray())
		post(phone, "invitation", template(phone, properties.invitationTemplate, language, mapOf("type" to "body", "parameters" to parameters)))
	}

	private fun post(phone: String, what: String, message: Map<String, Any>) {
		val masked = "***" + phone.takeLast(3)
		try {
			http.post()
				.uri("https://graph.facebook.com/{version}/{id}/messages", properties.apiVersion, properties.phoneNumberId)
				.headers { it.setBearerAuth(properties.accessToken) }
				.contentType(MediaType.APPLICATION_JSON)
				.body(message)
				.retrieve().toBodilessEntity()
			log.info("WhatsApp {} sent to {}", what, masked)
		} catch (ex: RestClientResponseException) {
			log.error("WhatsApp refused the {} for {}: {} {}", what, masked, ex.statusCode, ex.responseBodyAsString)
		} catch (ex: RestClientException) {
			log.error("WhatsApp could not be reached to send the {} for {}", what, masked, ex)
		}
	}

	private fun texts(vararg values: String) = values.map { mapOf("type" to "text", "text" to it) }

	private fun template(phone: String, name: String, language: String, vararg components: Map<String, Any>): Map<String, Any> = mapOf(
		"messaging_product" to "whatsapp",
		"recipient_type" to "individual",
		"to" to phone,
		"type" to "template",
		"template" to mapOf("name" to name, "language" to mapOf("code" to language), "components" to components.toList()),
	)
}
