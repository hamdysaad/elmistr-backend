package com.elmistr.backend.enums

/** One setting of a provider. A [secret] is stored encrypted and never sent back. */
class ProviderField(val name: String, val secret: Boolean = false, val required: Boolean = true, val format: Regex? = null)

private val TEMPLATE = Regex("[a-z0-9_]{1,512}")
private val CONTENT_ID = Regex("HX[0-9a-fA-F]{32}")
private val EMAIL = Regex("[^@\\s<>,;]+@[^@\\s<>,;]+\\.[^@\\s<>,;]+")

/**
 * The companies that can send codes, and what each needs to know. To add one, add it here and write its `CodeProviderClient`.
 * [channels] are those it can send by, each with the optional fields that it needs as well.
 */
enum class OtpProvider(val channels: Map<OtpChannel, Set<String>>, val fields: List<ProviderField>) {
	/** Meta's own API. */
	WHATSAPP_CLOUD(
		mapOf(OtpChannel.WHATSAPP to emptySet()),
		listOf(
			ProviderField("phoneNumberId", format = Regex("[0-9]{1,30}")),
			ProviderField("accessToken", secret = true),
			ProviderField("template", format = TEMPLATE),
			/** For parents whose child a teacher added. Without it nobody is invited. */
			ProviderField("invitationTemplate", required = false, format = TEMPLATE),
		),
	),
	SMS_MISR(
		mapOf(OtpChannel.SMS to emptySet()),
		listOf(
			ProviderField("clientId", format = Regex("[\\x21-\\x7E]{1,100}")),
			ProviderField("apiKey", secret = true),
			ProviderField("sender", format = Regex("[A-Za-z0-9=>^.&%* -]{1,11}")),
			ProviderField("templateEn", required = false),
			ProviderField("templateAr", required = false),
		),
	),
	TWILIO(
		mapOf(OtpChannel.SMS to setOf("sender"), OtpChannel.WHATSAPP to setOf("whatsAppSender", "whatsAppTemplateEn")),
		listOf(
			ProviderField("accountSid", format = Regex("AC[0-9a-fA-F]{32}")),
			ProviderField("authToken", secret = true),
			/** A phone number, a sender name, or the id of a messaging service. */
			ProviderField("sender", required = false),
			/** A phone number that Twilio connected to WhatsApp, and the ids of approved templates with the code as `{{1}}`. */
			ProviderField("whatsAppSender", required = false, format = Regex("\\+[0-9]{8,15}")),
			ProviderField("whatsAppTemplateEn", required = false, format = CONTENT_ID),
			ProviderField("whatsAppTemplateAr", required = false, format = CONTENT_ID),
		),
	),
	SMTP(
		mapOf(OtpChannel.EMAIL to emptySet()),
		listOf(
			ProviderField("host", format = Regex("[A-Za-z0-9.-]{1,253}")),
			ProviderField("port", format = Regex("[0-9]{1,5}")),
			ProviderField("username"),
			ProviderField("password", secret = true),
			ProviderField("fromEmail", format = EMAIL),
			ProviderField("fromName", required = false),
		),
	),
}
