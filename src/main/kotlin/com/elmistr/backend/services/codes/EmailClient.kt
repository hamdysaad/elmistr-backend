package com.elmistr.backend.services.codes

import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.enums.OtpProvider
import org.springframework.context.MessageSource
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mail.javamail.JavaMailSenderImpl
import org.springframework.mail.javamail.MimeMessageHelper
import org.springframework.stereotype.Component
import java.util.Locale

/** The words around a code, for providers without their own templates. */
@Component
class CodeTexts(private val messages: MessageSource) {
	fun sms(code: String, language: String) = text("code.sms", language, code)
	fun emailSubject(language: String) = text("code.email.subject", language)
	fun email(code: String, language: String) = text("code.email", language, code)

	private fun text(key: String, language: String, vararg args: Any): String =
		messages.getMessage(key, args.takeIf { it.isNotEmpty() }, Locale.forLanguageTag(language))
}

/** Any mail server that accepts SMTP with a password. Always encrypted: port 465 from the start, others with STARTTLS. */
@Component
class EmailClient(private val texts: CodeTexts) : CodeProviderClient {
	override val type = OtpProvider.SMTP

	override fun send(settings: Map<String, String>, channel: OtpChannel, to: String, code: String, language: String) {
		val mail = connect(settings)
		val message = mail.createMimeMessage()
		MimeMessageHelper(message, "UTF-8").apply {
			setFrom(settings.getValue("fromEmail"), settings["fromName"] ?: "Elmistr")
			setTo(to)
			setSubject(texts.emailSubject(language))
			setText(texts.email(code, language))
		}
		mail.send(message)
	}

	/** Replaced in tests. */
	internal fun connect(settings: Map<String, String>): JavaMailSender = JavaMailSenderImpl().apply {
		host = settings.getValue("host")
		port = settings.getValue("port").toInt()
		username = settings.getValue("username")
		password = settings.getValue("password")
		defaultEncoding = "UTF-8"
		javaMailProperties.putAll(
			mapOf(
				"mail.smtp.auth" to "true",
				if (port == 465) "mail.smtp.ssl.enable" to "true" else "mail.smtp.starttls.required" to "true",
				"mail.smtp.starttls.enable" to "true",
				"mail.smtp.ssl.checkserveridentity" to "true",
				"mail.smtp.connectiontimeout" to "5000",
				"mail.smtp.timeout" to "10000",
				"mail.smtp.writetimeout" to "10000",
			),
		)
	}
}
