package com.elmistr.backend.enums

/** How someone pays online. */
enum class PaymentMethod { CARD, WALLET, STORE }

private val INTEGRATION = Regex("[0-9]{1,12}")

/**
 * The companies that can take payments, and what each needs to know. [methods] has the field that each way of paying needs.
 * To add one, add it here and write its `PaymentGatewayClient`.
 */
enum class PaymentGatewayType(val fields: List<ProviderField>, val methods: Map<PaymentMethod, String>) {
	PAYMOB(
		listOf(
			ProviderField("publicKey", format = Regex("[A-Za-z0-9_-]{1,300}")),
			ProviderField("secretKey", secret = true, format = Regex("[A-Za-z0-9_-]{1,300}")),
			/** Proves that a callback is from Paymob. */
			ProviderField("hmacSecret", secret = true),
			/** Paymob has one integration for each way of paying. */
			ProviderField("cardIntegrationId", format = INTEGRATION),
			ProviderField("walletIntegrationId", required = false, format = INTEGRATION),
			ProviderField("storeIntegrationId", required = false, format = INTEGRATION),
		),
		mapOf(PaymentMethod.CARD to "cardIntegrationId", PaymentMethod.WALLET to "walletIntegrationId", PaymentMethod.STORE to "storeIntegrationId"),
	),
}
