package com.elmistr.backend.services.codes

import org.springframework.boot.context.properties.ConfigurationProperties

/** WhatsApp settings of the server, used while no WhatsApp provider is switched on in the dashboard. */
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
) {
	/** The settings of a WHATSAPP_CLOUD provider, or null when the server has none. */
	fun asProvider(): Map<String, String>? =
		mapOf("phoneNumberId" to phoneNumberId, "accessToken" to accessToken, "template" to template, "invitationTemplate" to invitationTemplate)
			.takeIf { phoneNumberId.isNotBlank() && accessToken.isNotBlank() }
}
