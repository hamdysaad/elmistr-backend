package com.elmistr.backend.services.stores

import com.elmistr.backend.enums.PlanPeriod
import com.elmistr.backend.enums.StorePurchaseStatus
import com.elmistr.backend.enums.StoreType
import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.ECDSASigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import java.math.BigDecimal
import java.security.KeyFactory
import java.security.interfaces.ECPrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

/**
 * The App Store Server API. Its key for a month is the number of the first transaction, and for a season that of the only one.
 * The answers come straight from Apple over TLS, so their signatures are not checked again. Notifications only tell what to ask for.
 */
@Component
class AppStoreClient(private val http: RestClient, private val json: JsonMapper) : StoreClient {
	override val type = StoreType.APP_STORE

	override fun findInvalid(settings: Map<String, String>): Set<String> = if (runCatching { token(settings) }.isSuccess) emptySet() else setOf("privateKey")

	override fun find(settings: Map<String, String>, key: String, period: PlanPeriod): StoreState? {
		val (host, info) = get(settings, "transactions/{id}", key) ?: return null
		val bought = decode(info["signedTransactionInfo"])
		check(bought["bundleId"].text() == settings.getValue("bundleId")) { "The purchase is of another app" }
		val isTest = host == TEST_HOST
		if (bought["type"].text() != "Auto-Renewable Subscription") {
			val order = order(bought)
			return StoreState(
				order.id, uuid(bought["appAccountToken"].text()), bought["productId"].text().orEmpty(),
				if (order.isRefunded) StorePurchaseStatus.REFUNDED else StorePurchaseStatus.PAID, null, false, isTest, order,
			)
		}
		val first = bought["originalTransactionId"].text() ?: return null
		val found = get(settings, "subscriptions/{id}", first)?.second?.get("data")?.values().orEmpty()
			.flatMap { it["lastTransactions"]?.values().orEmpty() }.find { it["originalTransactionId"].text() == first } ?: return null
		val latest = decode(found["signedTransactionInfo"])
		val renewal = found["signedRenewalInfo"]?.let(::decode)
		val status = when (found["status"].text()) {
			"1", "4" -> StorePurchaseStatus.PAID
			"5" -> StorePurchaseStatus.REFUNDED
			else -> StorePurchaseStatus.ENDED
		}
		// During the days that Apple tries another time to take the money, the plan goes on.
		val expiresAt = time(renewal?.get("gracePeriodExpiresDate")).takeIf { found["status"].text() == "4" } ?: time(latest["expiresDate"])
		return StoreState(
			first, uuid(latest["appAccountToken"].text()), latest["productId"].text().orEmpty(), status, expiresAt,
			status == StorePurchaseStatus.PAID && renewal?.get("autoRenewStatus").text() == "1", isTest, order(latest),
		)
	}

	/** The app does that at Apple. */
	override fun finish(settings: Map<String, String>, state: StoreState) = Unit

	override fun isRefunded(settings: Map<String, String>, orderId: String): Boolean =
		get(settings, "transactions/{id}", orderId)?.let { order(decode(it.second["signedTransactionInfo"])).isRefunded } == true

	override fun read(body: String): StoreNews? {
		val news = decode(json.readTree(body)["signedPayload"])
		val bought = decode(news["data"]?.get("signedTransactionInfo") ?: return null)
		val id = bought["transactionId"].text() ?: return null
		val period = if (bought["type"].text() == "Auto-Renewable Subscription") PlanPeriod.MONTH else PlanPeriod.SEASON
		return StoreNews(id, period, id.takeIf { news["notificationType"].text() in setOf("REFUND", "REVOKE") })
	}

	private fun order(transaction: JsonNode) = StoreOrder(
		checkNotNull(transaction["transactionId"].text()) { "The transaction has no number" }, time(transaction["purchaseDate"]) ?: Instant.now(),
		// In thousandths.
		transaction["price"].text()?.toLongOrNull()?.let { BigDecimal.valueOf(it, 3) }, transaction["currency"].text(), transaction["revocationDate"].text() != null,
	)

	/** Apple keeps purchases for testing on another server. Null when neither knows it. */
	private fun get(settings: Map<String, String>, path: String, id: String): Pair<String, JsonNode>? {
		for (host in listOf(HOST, TEST_HOST)) {
			try {
				val answer = http.get().uri("$host/inApps/v1/$path", id).header(HttpHeaders.AUTHORIZATION, "Bearer ${token(settings)}").retrieve().body(JsonNode::class.java)
				return host to answer!!
			} catch (ex: HttpClientErrorException) {
				if (ex.statusCode.value() !in setOf(400, 404)) throw ex
			}
		}
		return null
	}

	private fun token(settings: Map<String, String>): String {
		val key = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(pemBytes(settings.getValue("privateKey")))) as ECPrivateKey
		val now = Instant.now()
		val claims = JWTClaimsSet.Builder().issuer(settings.getValue("issuerId")).audience("appstoreconnect-v1").claim("bid", settings.getValue("bundleId"))
			.issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build()
		val header = JWSHeader.Builder(JWSAlgorithm.ES256).keyID(settings.getValue("keyId")).type(JOSEObjectType.JWT).build()
		return SignedJWT(header, claims).apply { sign(ECDSASigner(key)) }.serialize()
	}

	/** The middle part of what Apple signs. */
	private fun decode(signed: JsonNode?): JsonNode = json.readTree(Base64.getUrlDecoder().decode(checkNotNull(signed.text()) { "A signed part is missing" }.split('.')[1]))

	private fun time(value: JsonNode?): Instant? = value.text()?.toLongOrNull()?.let(Instant::ofEpochMilli)
	private fun uuid(text: String?): UUID? = text?.let { runCatching { UUID.fromString(it) }.getOrNull() }
	private fun JsonNode?.text(): String? = if (this == null || isNull || isContainer) null else asString().ifEmpty { null }

	private companion object {
		const val HOST = "https://api.storekit.apple.com"
		const val TEST_HOST = "https://api.storekit-sandbox.apple.com"
	}
}
