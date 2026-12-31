package com.elmistr.backend.services

import com.elmistr.backend.config.JwtProperties
import com.elmistr.backend.entities.StoreAccount
import com.elmistr.backend.enums.StoreType
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.InvalidFieldsException
import com.elmistr.backend.exceptions.ServiceUnavailableException
import com.elmistr.backend.repositories.PlanRepository
import com.elmistr.backend.repositories.StoreAccountRepository
import com.elmistr.backend.requests.UpdateStoreRequest
import com.elmistr.backend.responses.StoreFieldResponse
import com.elmistr.backend.responses.StoreProductResponse
import com.elmistr.backend.responses.StoreResponse
import com.elmistr.backend.responses.StoreSettingsResponse
import com.elmistr.backend.services.codes.ProviderSettings
import com.elmistr.backend.services.payments.PaymentProperties
import com.elmistr.backend.services.stores.StoreClient
import com.elmistr.backend.services.stores.StoreNews
import com.elmistr.backend.services.stores.StoreProduct
import java.security.MessageDigest
import java.time.Instant
import java.util.HexFormat
import javax.crypto.Mac
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.client.RestClientResponseException

/** Our accounts at the stores in which teachers buy plans. */
@Service
class StoreAccountService(
	private val accounts: StoreAccountRepository,
	private val plans: PlanRepository,
	private val settings: ProviderSettings,
	private val properties: PaymentProperties,
	private val jwt: JwtProperties,
	clients: List<StoreClient>,
	transaction: TransactionTemplate,
) : TransactionalService(transaction) {
	private val log = LoggerFactory.getLogger(javaClass)
	private val clients = clients.associateBy { it.type }

	/** A store that is new in the code appears in the dashboard by itself, switched off. */
	fun addMissing() = inTransaction { (StoreType.entries - accounts.findAll().map { it.type }.toSet()).forEach { accounts.save(StoreAccount(it)) } }

	fun list(): StoreSettingsResponse = inTransaction {
		val prices = plans.findAll().associateBy { it.code }
		val products = StoreProduct.ALL.map { product ->
			val price = prices.getValue(product.plan).price(product.period) - (product.from?.let { prices.getValue(it).price(product.period) } ?: 0)
			StoreProductResponse(product.id, product.plan, product.period, product.from, price)
		}
		StoreSettingsResponse(accounts.findAll().sortedBy { it.type }.map(::respond), products)
	}

	fun update(type: StoreType, request: UpdateStoreRequest): StoreResponse = inTransaction {
		val account = find(type)
		if (request.settings.isNotEmpty()) {
			settings.change(account, request.settings)
			val invalid = clients.getValue(type).findInvalid(settings.all(account))
			if (invalid.isNotEmpty()) throw InvalidFieldsException(invalid.associate { "settings.$it" to "validation.invalid" })
			// It was about the old settings.
			account.lastFailedAt = null
			account.lastError = null
		}
		request.allowsTests?.let { account.allowsTests = it }
		accounts.flush()
		respond(account)
	}

	/** Nothing can be bought in one that is switched off, but what was bought before still renews and ends. */
	fun setActive(type: StoreType, active: Boolean): StoreResponse = inTransaction {
		val account = find(type)
		if (active && !settings.isReady(account)) throw ConflictException(ErrorCode.STORE_NOT_READY)
		account.active = active
		accounts.flush()
		respond(account)
	}

	/** Where plans can be bought now. */
	fun active(): List<StoreType> = accounts.findAll().filter { it.active && settings.isReady(it) }.map { it.type }.sorted()

	/** Null when it was not set up. */
	fun ready(type: StoreType): StoreAccount? = accounts.findByType(type)?.takeIf(settings::isReady)

	/** Asks the store. Never call it in a transaction, because it can be slow. */
	fun <T> ask(account: StoreAccount, question: StoreClient.(Map<String, String>) -> T): T {
		try {
			val answer = clients.getValue(account.type).question(settings.all(account))
			accounts.recordUsed(account.requireId(), Instant.now())
			return answer
		} catch (ex: Exception) {
			val reason = if (ex is RestClientResponseException) "HTTP ${ex.statusCode.value()} ${ex.responseBodyAsString}" else ex.message ?: ex.javaClass.simpleName
			val error = reason.replace(Regex("\\s+"), " ").trim().take(300)
			accounts.recordFailed(account.requireId(), Instant.now(), error)
			log.error("{} did not answer about a purchase: {}", account.type, error)
			throw ServiceUnavailableException(ErrorCode.STORE_UNAVAILABLE)
		}
	}

	fun read(type: StoreType, body: String): StoreNews? = try {
		clients.getValue(type).read(body)
	} catch (ex: Exception) {
		throw BadRequestException(ErrorCode.INVALID_STORE_NOTIFICATION)
	}

	/** Only the stores know the address with it. A notification proves nothing by itself, but each one makes us ask the store. */
	fun isKey(type: StoreType, key: String): Boolean = MessageDigest.isEqual(keyOf(type).toByteArray(), key.toByteArray())

	private fun keyOf(type: StoreType): String =
		Mac.getInstance("HmacSHA256").run { init(jwt.key); HexFormat.of().formatHex(doFinal("store-notifications:$type".toByteArray())) }.take(40)

	private fun find(type: StoreType): StoreAccount = accounts.findByType(type).orNotFound(ErrorCode.STORE_NOT_FOUND)

	private fun respond(account: StoreAccount) = StoreResponse(
		account.type, account.active, settings.isReady(account), account.allowsTests, account.fields.map { StoreFieldResponse(it.name, it.secret, it.required, it.isFile) },
		settings.visible(account), if (properties.canReceive) "${properties.publicUrl.trimEnd('/')}/api/store-notifications/${account.type}/${keyOf(account.type)}" else null,
		account.lastUsedAt, account.lastFailedAt, account.lastError,
	)
}
