package com.elmistr.backend.services.stores

import com.elmistr.backend.enums.PlanPeriod
import com.elmistr.backend.enums.StorePurchaseStatus
import com.elmistr.backend.enums.StoreType
import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import java.math.BigDecimal
import java.security.KeyFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

/** The Google Play Developer API. Its key for a purchase is the "purchase token". */
@Component
class GooglePlayClient(private val http: RestClient, private val json: JsonMapper) : StoreClient {
	override val type = StoreType.GOOGLE_PLAY
	private val tokens = ConcurrentHashMap<String, Pair<String, Instant>>()

	override fun findInvalid(settings: Map<String, String>): Set<String> =
		if (runCatching { signer(settings) }.isSuccess) emptySet() else setOf("serviceAccount")

	override fun find(settings: Map<String, String>, key: String, period: PlanPeriod): StoreState? = try {
		if (period == PlanPeriod.MONTH) month(settings, key) else season(settings, key)
	} catch (ex: HttpClientErrorException) {
		// 410 is one that ended long ago.
		if (ex.statusCode.value() in setOf(400, 404, 410)) null else throw ex
	}

	private fun month(settings: Map<String, String>, key: String): StoreState? {
		val found = get(settings, "purchases/subscriptionsv2/tokens/{token}", key)
		// A smaller plan that starts later is in the list too, but not paid yet.
		val items = found["lineItems"]?.values().orEmpty()
		val item = items.filter { it["latestSuccessfulOrderId"].text() != null }.maxByOrNull { it["expiryTime"].text().orEmpty() } ?: items.firstOrNull() ?: return null
		val expiresAt = item["expiryTime"].text()?.let(Instant::parse)
		val order = item["latestSuccessfulOrderId"].text()?.let { order(settings, it) }
		val status = when (found["subscriptionState"].text()) {
			"SUBSCRIPTION_STATE_PENDING" -> StorePurchaseStatus.WAITING
			"SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED" -> StorePurchaseStatus.FAILED
			// A cancelled one goes on until it expires.
			"SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_CANCELED", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD" ->
				if (expiresAt != null && expiresAt > Instant.now()) StorePurchaseStatus.PAID else StorePurchaseStatus.ENDED
			else -> if (order?.isRefunded == true) StorePurchaseStatus.REFUNDED else StorePurchaseStatus.ENDED
		}
		return StoreState(
			key, uuid(found["externalAccountIdentifiers"]?.get("obfuscatedExternalAccountId").text()), item["productId"].text().orEmpty(), status, expiresAt,
			status == StorePurchaseStatus.PAID && item["autoRenewingPlan"]?.get("autoRenewEnabled").text() == "true", found["testPurchase"] != null, order,
			found["acknowledgementState"].text() == "ACKNOWLEDGEMENT_STATE_PENDING", found["linkedPurchaseToken"].text(),
		)
	}

	private fun season(settings: Map<String, String>, key: String): StoreState? {
		val found = get(settings, "purchases/productsv2/tokens/{token}", key)
		val item = found["productLineItem"]?.values()?.firstOrNull() ?: return null
		val state = found["purchaseStateContext"]?.get("purchaseState").text()
		val order = found["orderId"].text()?.takeIf { state != "PENDING" }?.let { order(settings, it) }
		val status = when {
			order?.isRefunded == true -> StorePurchaseStatus.REFUNDED
			state == "PURCHASED" -> StorePurchaseStatus.PAID
			state == "PENDING" -> StorePurchaseStatus.WAITING
			else -> StorePurchaseStatus.FAILED
		}
		return StoreState(
			key, uuid(found["obfuscatedExternalAccountId"].text()), item["productId"].text().orEmpty(), status, null, false, found["testPurchaseContext"] != null, order,
			item["productOfferDetails"]?.get("consumptionState").text() != "CONSUMPTION_STATE_CONSUMED",
		)
	}

	/** Needs the permission to see financial data. Without it the plan still works, but we do not know what was paid. */
	private fun order(settings: Map<String, String>, id: String): StoreOrder {
		val order = try {
			get(settings, "orders/{order}", id)
		} catch (ex: HttpClientErrorException) {
			log.warn("Google Play does not show the order {}: {}", id, ex.statusCode)
			return StoreOrder(id, Instant.now(), null, null, false)
		}
		val total = order["total"]
		val amount = total?.let { BigDecimal(it["units"].text() ?: "0") + BigDecimal.valueOf(it["nanos"].text()?.toLong() ?: 0, 9) }
		return StoreOrder(id, order["createTime"].text()?.let(Instant::parse) ?: Instant.now(), amount, total?.get("currencyCode").text(), order["state"].text() == "REFUNDED")
	}

	override fun isRefunded(settings: Map<String, String>, orderId: String): Boolean = order(settings, orderId).isRefunded

	override fun finish(settings: Map<String, String>, state: StoreState) {
		val path = if (state.expiresAt != null) "purchases/subscriptions/{product}/tokens/{token}:acknowledge" else "purchases/products/{product}/tokens/{token}:consume"
		http.post().uri("$API/$path", settings.getValue("packageName"), state.productId, state.key).header(HttpHeaders.AUTHORIZATION, "Bearer ${accessToken(settings)}")
			.contentType(MediaType.APPLICATION_JSON).body(emptyMap<String, String>()).retrieve().toBodilessEntity()
	}

	/** Sent by Google Cloud Pub/Sub, which packs it in another message. */
	override fun read(body: String): StoreNews? {
		val packed = json.readTree(body)["message"]?.get("data").text() ?: return null
		val news = json.readTree(Base64.getDecoder().decode(packed))
		news["subscriptionNotification"]?.let { return StoreNews(it["purchaseToken"].text() ?: return null, PlanPeriod.MONTH) }
		news["oneTimeProductNotification"]?.let { return StoreNews(it["purchaseToken"].text() ?: return null, PlanPeriod.SEASON) }
		val voided = news["voidedPurchaseNotification"] ?: return null
		return StoreNews(voided["purchaseToken"].text() ?: return null, if (voided["productType"].text() == "1") PlanPeriod.MONTH else PlanPeriod.SEASON, voided["orderId"].text())
	}

	private fun get(settings: Map<String, String>, path: String, key: String): JsonNode =
		http.get().uri("$API/$path", settings.getValue("packageName"), key).header(HttpHeaders.AUTHORIZATION, "Bearer ${accessToken(settings)}")
			.retrieve().body(JsonNode::class.java)!!

	/** Google gives one for an hour. */
	private fun accessToken(settings: Map<String, String>): String {
		val (email, signer) = signer(settings)
		val now = Instant.now()
		tokens[email]?.takeIf { it.second > now }?.let { return it.first }
		val claims = JWTClaimsSet.Builder().issuer(email).audience(TOKEN_URL).claim("scope", "https://www.googleapis.com/auth/androidpublisher")
			.issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(3600))).build()
		val jwt = SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT).build(), claims).apply { sign(signer) }.serialize()
		val form = LinkedMultiValueMap(mapOf("grant_type" to listOf("urn:ietf:params:oauth:grant-type:jwt-bearer"), "assertion" to listOf(jwt)))
		val answer = http.post().uri(TOKEN_URL).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode::class.java)
		val token = checkNotNull(answer?.get("access_token").text()) { "Google gave no access token" }
		tokens[email] = token to now.plusSeconds(3000)
		return token
	}

	private fun signer(settings: Map<String, String>): Pair<String, RSASSASigner> {
		val file = json.readTree(settings.getValue("serviceAccount"))
		val key = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(pemBytes(file["private_key"].text()!!)))
		return file["client_email"].text()!! to RSASSASigner(key)
	}

	private fun uuid(text: String?): UUID? = text?.let { runCatching { UUID.fromString(it) }.getOrNull() }
	private fun JsonNode?.text(): String? = if (this == null || isNull || isContainer) null else asString().ifEmpty { null }

	private companion object {
		val log = LoggerFactory.getLogger(GooglePlayClient::class.java)!!
		const val API = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{package}"
		const val TOKEN_URL = "https://oauth2.googleapis.com/token"
	}
}
