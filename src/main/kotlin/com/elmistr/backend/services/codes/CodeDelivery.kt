package com.elmistr.backend.services.codes

import com.elmistr.backend.entities.CodeProvider
import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.enums.OtpProvider
import com.elmistr.backend.repositories.CodeChannelRepository
import com.elmistr.backend.repositories.CodeProviderRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClientResponseException
import java.time.Instant

/** Sends codes and invitations with the providers that are switched on in the dashboard, or else with the settings of the server. */
@Component
class CodeDelivery(
	private val providers: CodeProviderRepository,
	private val channels: CodeChannelRepository,
	private val settings: ProviderSettings,
	private val otp: OtpProperties,
	private val server: WhatsAppProperties,
	private val mail: MailProperties,
	private val whatsApp: WhatsAppClient,
	clients: List<CodeProviderClient>,
) : CodeSender, InvitationSender {
	private val log = LoggerFactory.getLogger(javaClass)
	private val clients = clients.associateBy { it.type }

	init {
		if (otp.isFixed) log.warn("OTP_FIXED_CODE is on: anyone can sign in with any phone number. Never use it in production")
	}

	/** One way to send a code. A [provider] of null stands for the settings of the server. */
	private class Route(val channel: OtpChannel, val provider: CodeProvider?)

	private fun routes(): List<Route> {
		val active = providers.findByActiveTrueOrderBySortOrderAscIdAsc().map { it to settings.channels(it) }
		return activeChannels().flatMap { channel ->
			active.filter { (_, own) -> channel in own }.map { (provider) -> Route(channel, provider) }
				.ifEmpty { listOfNotNull(Route(channel, null).takeIf { serverHas(channel) }) }
		}
	}

	private fun activeChannels() = channels.findAllByOrderBySortOrder().filter { it.active }.map { it.channel }

	/** Whether the server can send by this channel without a provider from the dashboard. */
	fun serverHas(channel: OtpChannel): Boolean = serverSettings(channel) != null || (channel == OtpChannel.WHATSAPP && server.logCodes)

	private fun serverSettings(channel: OtpChannel): Map<String, String>? = when (channel) {
		OtpChannel.WHATSAPP -> server.asProvider()
		OtpChannel.EMAIL -> mail.asProvider()
		OtpChannel.SMS -> null
	}

	override fun canSend(emailToo: Boolean): Boolean = otp.isFixed || channels(emailToo).isNotEmpty()

	/** With a fixed code nothing is sent, so a channel needs no provider. */
	override fun channels(emailToo: Boolean): List<OtpChannel> =
		(if (otp.isFixed) activeChannels() else routes().map { it.channel }.distinct()).filter { emailToo || it != OtpChannel.EMAIL }

	override fun send(to: CodeRecipient, code: String, language: String, channel: OtpChannel?, beforeEmail: () -> Unit) {
		if (otp.isFixed) return
		for (route in routes().filter { channel == null || it.channel == channel }) {
			val address = (if (route.channel == OtpChannel.EMAIL) to.email else to.phone) ?: continue
			if (route.channel == OtpChannel.EMAIL) beforeEmail()
			if (route.provider == null) {
				if (route.channel == OtpChannel.WHATSAPP && server.logCodes) {
					log.warn("WHATSAPP_LOG_CODES is on, so nothing was sent. Code for {}: {}", address, code)
					return
				}
				val client = clients.getValue(if (route.channel == OtpChannel.EMAIL) OtpProvider.SMTP else OtpProvider.WHATSAPP_CLOUD)
				val error = failure(code) { client.send(checkNotNull(serverSettings(route.channel)), route.channel, address, code, language) }
				if (error == null) return
				log.error("The {} settings of the server could not send a code: {}", route.channel, error)
			} else if (sendWith(route.provider, route.channel, address, code, language) == null) {
				return
			}
		}
		log.error("No provider could send a code by {}", channel ?: "any channel")
	}

	/** Returns what went wrong, or null when the provider accepted the code. */
	fun sendWith(provider: CodeProvider, channel: OtpChannel, to: String, code: String, language: String): String? {
		val error = failure(code) { clients.getValue(provider.type).send(all(provider), channel, to, code, language) }
		val id = provider.requireId()
		if (error == null) {
			providers.recordSent(id, Instant.now())
			log.info("{} accepted a code by {}", provider.type, channel)
		} else {
			providers.recordFailed(id, Instant.now(), error)
			log.error("{} could not send a code by {}: {}", provider.type, channel, error)
		}
		return error
	}

	override val canInvite: Boolean
		get() {
			val provider = whatsAppProvider()
			val template = if (provider != null) settings.visible(provider)["invitationTemplate"] else server.invitationTemplate.takeIf { serverHas(OtpChannel.WHATSAPP) }
			return !template.isNullOrBlank()
		}

	override fun invite(phone: String, teacher: String, student: String, language: String) {
		val provider = whatsAppProvider()
		if (provider == null && server.logCodes) {
			log.warn("WHATSAPP_LOG_CODES is on, so nothing was sent. Invitation for {}: {} added {}", phone, teacher, student)
			return
		}
		failure { whatsApp.invite(if (provider != null) all(provider) else checkNotNull(server.asProvider()), phone, teacher, student, language) }
			?.let { log.error("WhatsApp could not send an invitation: {}", it) }
	}

	private fun whatsAppProvider() = providers.findByActiveTrueOrderBySortOrderAscIdAsc().find { it.type == OtpProvider.WHATSAPP_CLOUD }

	private fun all(provider: CodeProvider): Map<String, String> =
		settings.visible(provider) + checkNotNull(settings.secrets(provider)) { "The password or key is missing. Enter it again" }

	/** The reason is shown to admins, so it must not contain the code. */
	private fun failure(code: String? = null, action: () -> Unit): String? = try {
		action()
		null
	} catch (ex: Exception) {
		val reason = if (ex is RestClientResponseException) "HTTP ${ex.statusCode.value()} ${ex.responseBodyAsString}" else ex.message ?: ex.javaClass.simpleName
		(if (code == null) reason else reason.replace(code, "******")).replace(Regex("\\s+"), " ").trim().take(300)
	}
}
