package com.elmistr.backend.enums

/** One setting of a provider. A [secret] is stored encrypted and never sent back. */
class ProviderField(
	val name: String,
	val secret: Boolean = false,
	val required: Boolean = true,
	val format: Regex? = null,
	/** The content of a file, with more than one line. */
	val isFile: Boolean = false,
)

private val TEMPLATE = Regex("[a-z0-9_]{1,512}")
/** From 1 to 65535. */
private val PORT = Regex("0*([1-9][0-9]{0,3}|[1-5][0-9]{4}|6[0-4][0-9]{3}|65[0-4][0-9]{2}|655[0-2][0-9]|6553[0-5])")
private val EMAIL = Regex("[^@\\s<>,;]+@[^@\\s<>,;]+\\.[^@\\s<>,;]+")

/**
 * The companies that can send codes, each by one channel, and what each needs to know.
 * To add one, add it here and write its `CodeProviderClient`.
 */
enum class OtpProvider(val channel: OtpChannel, val fields: List<ProviderField>) {
	/** Meta's own API. */
	WHATSAPP_CLOUD(
		OtpChannel.WHATSAPP,
		listOf(
			ProviderField("phoneNumberId", format = Regex("[0-9]{1,30}")),
			ProviderField("accessToken", secret = true),
			ProviderField("template", format = TEMPLATE),
			/** For parents whose child a teacher added. Without it nobody is invited. */
			ProviderField("invitationTemplate", required = false, format = TEMPLATE),
		),
	),
	SMS_MISR(
		OtpChannel.SMS,
		listOf(
			ProviderField("clientId", format = Regex("[\\x21-\\x7E]{1,100}")),
			ProviderField("apiKey", secret = true),
			ProviderField("sender", format = Regex("[A-Za-z0-9=>^.&%* -]{1,11}")),
			ProviderField("templateEn", required = false),
			ProviderField("templateAr", required = false),
		),
	),
	TWILIO(
		OtpChannel.SMS,
		listOf(
			ProviderField("accountSid", format = Regex("AC[0-9a-fA-F]{32}")),
			ProviderField("authToken", secret = true),
			/** A phone number, a sender name, or the id of a messaging service. */
			ProviderField("sender"),
		),
	),
	SMTP(
		OtpChannel.EMAIL,
		listOf(
			ProviderField("host", format = Regex("[A-Za-z0-9.-]{1,253}")),
			ProviderField("port", format = PORT),
			ProviderField("username"),
			ProviderField("password", secret = true),
			ProviderField("fromEmail", format = EMAIL),
			ProviderField("fromName", required = false),
		),
	),
}
