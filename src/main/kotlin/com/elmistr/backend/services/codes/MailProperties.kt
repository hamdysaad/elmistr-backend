package com.elmistr.backend.services.codes

import org.springframework.boot.context.properties.ConfigurationProperties

/** Mail account of the server, used while no email provider is switched on in the dashboard. */
@ConfigurationProperties("app.mail")
data class MailProperties(
	val host: String = "",
	val port: Int = 587,
	val username: String = "",
	val password: String = "",
	/** Empty uses [username]. */
	val fromEmail: String = "",
	val fromName: String = "",
) {
	/** The settings of an SMTP provider, or null when the server has none. */
	fun asProvider(): Map<String, String>? = mapOf(
		"host" to host, "port" to port.toString(), "username" to username, "password" to password,
		"fromEmail" to fromEmail.ifBlank { username }, "fromName" to fromName.ifBlank { "Elmistr" },
	).takeIf { host.isNotBlank() && username.isNotBlank() && password.isNotBlank() }
}
