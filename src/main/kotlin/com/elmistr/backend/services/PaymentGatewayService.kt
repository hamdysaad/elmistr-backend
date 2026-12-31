package com.elmistr.backend.services

import com.elmistr.backend.entities.PaymentGateway
import com.elmistr.backend.enums.PaymentGatewayType
import com.elmistr.backend.enums.PaymentMethod
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.PaymentGatewayRepository
import com.elmistr.backend.responses.CodeProviderFieldResponse
import com.elmistr.backend.responses.PaymentGatewayResponse
import com.elmistr.backend.responses.PaymentSettingsResponse
import com.elmistr.backend.services.codes.ProviderSettings
import com.elmistr.backend.services.payments.Checkout
import com.elmistr.backend.services.payments.PaymentGatewayClient
import com.elmistr.backend.services.payments.PaymentNews
import com.elmistr.backend.services.payments.PaymentOrder
import com.elmistr.backend.services.payments.PaymentProperties
import org.slf4j.LoggerFactory
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.client.RestClientResponseException
import java.time.Instant
import java.util.UUID

/** The companies that take payments. Several can be on: the first is used, and the next one when it fails. */
@Service
class PaymentGatewayService(
	private val gateways: PaymentGatewayRepository,
	private val settings: ProviderSettings,
	private val properties: PaymentProperties,
	clients: List<PaymentGatewayClient>,
	transaction: TransactionTemplate,
) : TransactionalService(transaction) {
	private val log = LoggerFactory.getLogger(javaClass)
	private val clients = clients.associateBy { it.type }

	fun list(): PaymentSettingsResponse = inTransaction { PaymentSettingsResponse(properties.canReceive, gateways.findAllByOrderBySortOrderAscIdAsc().map(::respond)) }

	/** Adds a row for each gateway of the code that has none, last in the order. */
	fun addMissing() = inTransaction {
		val all = gateways.findAllLocked()
		val last = all.maxOfOrNull { it.sortOrder } ?: 0
		(PaymentGatewayType.entries - all.map { it.type }.toSet()).forEachIndexed { index, type ->
			gateways.save(PaymentGateway(type, settings = "{}", secrets = "", sortOrder = last + index + 1))
		}
	}

	fun update(id: UUID, changes: Map<String, String>): PaymentGatewayResponse = inTransaction {
		val gateway = find(id)
		settings.change(gateway, changes)
		// It was about the old settings.
		gateway.lastFailedAt = null
		gateway.lastError = null
		gateways.flush()
		respond(gateway)
	}

	/** One that is switched off takes no new payments, but still tells us about those that it has. */
	fun setActive(id: UUID, active: Boolean): PaymentGatewayResponse = inTransaction {
		val gateway = find(id)
		if (active && !settings.isReady(gateway)) throw ConflictException(ErrorCode.PAYMENT_GATEWAY_NOT_READY)
		gateway.active = active
		gateways.flush()
		respond(gateway)
	}

	fun reorder(order: List<UUID>): PaymentSettingsResponse {
		inTransaction {
			val all = gateways.findAllLocked()
			if (order.size != all.size || order.toSet() != all.map { it.requireId() }.toSet()) throw BadRequestException(ErrorCode.INVALID_GATEWAY_ORDER)
			all.forEach { it.sortOrder = order.indexOf(it.requireId()) + 1 }
		}
		return list()
	}

	/** The ways in which can be paid now. */
	fun methods(): List<PaymentMethod> = usable().flatMap(::methodsOf).distinct().sorted()

	/** Uses the first gateway that can do it. Null when none could. Never call it in a transaction, because it can be slow. */
	fun checkout(order: (callbackUrl: String, returnUrl: String) -> PaymentOrder, method: PaymentMethod): Pair<PaymentGatewayType, Checkout>? {
		for (gateway in usable().filter { method in methodsOf(it) }) {
			try {
				val checkout = clients.getValue(gateway.type).create(settings.all(gateway), order(properties.callbackUrl(gateway.type), properties.returnUrl))
				gateways.recordUsed(gateway.requireId(), Instant.now())
				return gateway.type to checkout
			} catch (ex: Exception) {
				val reason = if (ex is RestClientResponseException) "HTTP ${ex.statusCode.value()} ${ex.responseBodyAsString}" else ex.message ?: ex.javaClass.simpleName
				val error = reason.replace(Regex("\\s+"), " ").trim().take(300)
				gateways.recordFailed(gateway.requireId(), Instant.now(), error)
				log.error("{} could not prepare a payment: {}", gateway.type, error)
			}
		}
		return null
	}

	/** Refuses a callback that is not from the gateway. */
	fun read(type: PaymentGatewayType, body: String, signature: String?): PaymentNews {
		val gateway = gateways.findByType(type)?.takeIf(settings::isReady)
		return gateway?.let { clients.getValue(type).read(settings.all(it), body, signature) } ?: throw BadRequestException(ErrorCode.INVALID_PAYMENT_CALLBACK)
	}

	private fun usable() = if (properties.canReceive) gateways.findAllByOrderBySortOrderAscIdAsc().filter { it.active && settings.isReady(it) } else emptyList()
	private fun methodsOf(gateway: PaymentGateway): List<PaymentMethod> = settings.visible(gateway).let { has -> gateway.type.methods.filterValues { it in has }.keys.toList() }
	private fun find(id: UUID): PaymentGateway = gateways.findByIdOrNull(id).orNotFound(ErrorCode.PAYMENT_GATEWAY_NOT_FOUND)

	private fun respond(gateway: PaymentGateway): PaymentGatewayResponse {
		val visible = settings.visible(gateway)
		return PaymentGatewayResponse(
			gateway.requireId(), gateway.type, gateway.active, settings.isReady(gateway), clients.getValue(gateway.type).isTest(visible), methodsOf(gateway),
			gateway.fields.map { CodeProviderFieldResponse(it.name, it.secret, it.required) }, visible, gateway.lastUsedAt, gateway.lastFailedAt, gateway.lastError,
		)
	}
}
