package com.elmistr.backend.services

import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.entities.CodeProvider
import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.enums.OtpProvider
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.InvalidFieldsException
import com.elmistr.backend.repositories.CodeChannelRepository
import com.elmistr.backend.repositories.CodeProviderRepository
import com.elmistr.backend.requests.TestCodeProviderRequest
import com.elmistr.backend.requests.UpdateCodeProviderRequest
import com.elmistr.backend.responses.CodeChannelResponse
import com.elmistr.backend.responses.CodeProviderFieldResponse
import com.elmistr.backend.responses.CodeProviderResponse
import com.elmistr.backend.responses.CodeProviderTestResponse
import com.elmistr.backend.responses.CodeSettingsResponse
import com.elmistr.backend.services.codes.CodeDelivery
import com.elmistr.backend.services.codes.OtpProperties
import com.elmistr.backend.services.codes.ProviderSettings
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

/** The settings of one-time codes: the channels, and the providers of each. Both are switched on or off and tried in order. */
@Service
class CodeProviderService(
	private val providers: CodeProviderRepository,
	private val channels: CodeChannelRepository,
	private val settings: ProviderSettings,
	private val delivery: CodeDelivery,
	private val otp: OtpProperties,
	transaction: TransactionTemplate,
) : TransactionalService(transaction) {

	fun list(): CodeSettingsResponse = inTransaction {
		val byChannel = providers.findAllByOrderBySortOrderAscIdAsc().groupBy { it.type.channel }
		CodeSettingsResponse(
			fixedCode = otp.isFixed,
			channels = channels.findAllByOrderBySortOrder().map { place ->
				val own = byChannel[place.channel].orEmpty()
				val none = own.none { it.active && settings.isReady(it) }
				CodeChannelResponse(place.channel, place.active, place.active && none && delivery.serverHas(place.channel), own.map(::respond))
			},
		)
	}

	/** Adds a row for each provider of the code that has none, last in the order. */
	fun addMissing() = inTransaction {
		channels.findAllLocked()
		val all = providers.findAll()
		val last = all.maxOfOrNull { it.sortOrder } ?: 0
		(OtpProvider.entries - all.map { it.type }.toSet()).forEachIndexed { index, type ->
			providers.save(CodeProvider(type, settings = "{}", secrets = "").apply { sortOrder = last + index + 1 })
		}
	}

	fun update(id: UUID, request: UpdateCodeProviderRequest): CodeProviderResponse = inTransaction {
		val provider = find(id)
		val fields = provider.type.fields.map { it.name }
		val secrets = provider.type.fields.filter { it.secret }.map { it.name }
		// Without the settings that an older version had.
		val before = (settings.visible(provider) + settings.secrets(provider).orEmpty()).filterKeys { it in fields }
		val (visible, secret) = check(provider.type, before + request.settings.filterNot { (name, value) -> name in secrets && value.isBlank() })
		provider.settings = settings.write(visible)
		provider.secrets = settings.writeSecrets(secret)
		// It was about the old settings.
		provider.lastFailedAt = null
		provider.lastError = null
		providers.flush()
		respond(provider)
	}

	fun setActive(id: UUID, active: Boolean): CodeProviderResponse = inTransaction {
		val provider = find(id)
		if (active && !settings.isReady(provider)) throw ConflictException(ErrorCode.CODE_PROVIDER_NOT_READY)
		provider.active = active
		providers.flush()
		respond(provider)
	}

	fun reorder(channel: OtpChannel, order: List<UUID>): CodeSettingsResponse {
		inTransaction {
			channels.findAllLocked()
			val all = providers.findAll().filter { it.type.channel == channel }
			if (order.size != all.size || order.toSet() != all.map { it.requireId() }.toSet()) throw BadRequestException(ErrorCode.INVALID_PROVIDER_ORDER)
			all.forEach { it.sortOrder = order.indexOf(it.requireId()) + 1 }
		}
		return list()
	}

	fun setChannelActive(channel: OtpChannel, active: Boolean): CodeSettingsResponse {
		inTransaction { channels.findAllLocked().single { it.channel == channel }.active = active }
		return list()
	}

	fun reorderChannels(order: List<OtpChannel>): CodeSettingsResponse {
		if (order.size != OtpChannel.entries.size || order.toSet().size != order.size) throw BadRequestException(ErrorCode.INVALID_CHANNEL_ORDER)
		inTransaction { channels.findAllLocked().forEach { it.sortOrder = order.indexOf(it.channel) + 1 } }
		return list()
	}

	/** Works for a provider that is switched off, and also while the server has a fixed code. */
	fun test(id: UUID, request: TestCodeProviderRequest, language: String): CodeProviderTestResponse {
		val provider = inTransaction { find(id) }
		val channel = provider.type.channel
		if (!settings.isReady(provider)) throw ConflictException(ErrorCode.CODE_PROVIDER_NOT_READY)
		val to = if (channel == OtpChannel.EMAIL) Identifiers.email(request.to) else Identifiers.phone(request.to)
		if (channel == OtpChannel.EMAIL && !EMAIL.matches(to)) throw InvalidFieldsException(mapOf("to" to "validation.email"))
		val error = delivery.sendWith(provider, to, TEST_CODE, language)
		return CodeProviderTestResponse(sent = error == null, error = error)
	}

	private fun find(id: UUID): CodeProvider = providers.findByIdOrNull(id).orNotFound(ErrorCode.CODE_PROVIDER_NOT_FOUND)

	private fun respond(provider: CodeProvider) = CodeProviderResponse(
		provider.requireId(), provider.type, provider.active, settings.isReady(provider),
		provider.type.fields.map { CodeProviderFieldResponse(it.name, it.secret, it.required) }, settings.visible(provider),
		provider.lastSentAt, provider.lastFailedAt, provider.lastError,
	)

	/** Returns the visible settings and the secrets. */
	private fun check(type: OtpProvider, values: Map<String, String>): Pair<Map<String, String>, Map<String, String>> {
		val given = values.mapValues { it.value.trim() }.filterValues { it.isNotEmpty() }
		val errors = mutableMapOf<String, String>()
		(given.keys - type.fields.map { it.name }.toSet()).forEach { errors["settings.$it"] = "validation.invalid" }
		for (field in type.fields) {
			val value = given[field.name]
			if (value == null) {
				if (field.required) errors["settings.${field.name}"] = "validation.required"
			} else if (value.length > MAX_LENGTH || value.any { it.isISOControl() } || field.format?.matches(value) == false) {
				errors["settings.${field.name}"] = "validation.invalid"
			}
		}
		if (type == OtpProvider.SMTP && given["port"]?.toIntOrNull()?.let { it in 1..65535 } == false) errors["settings.port"] = "validation.invalid"
		if (errors.isNotEmpty()) throw InvalidFieldsException(errors)
		val secret = type.fields.filter { it.secret }.map { it.name }.toSet()
		return given.filterKeys { it !in secret } to given.filterKeys { it in secret }
	}

	private companion object {
		const val TEST_CODE = "123456"
		const val MAX_LENGTH = 1000
		val EMAIL = Regex("[^@\\s<>,;]+@[^@\\s<>,;]+\\.[^@\\s<>,;]+")
	}
}
