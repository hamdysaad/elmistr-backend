package com.elmistr.backend.enums

/** The stores in which teachers buy a plan, and what each needs to know. To add one, add it here and write its `StoreClient`. */
enum class StoreType(val fields: List<ProviderField>) {
	GOOGLE_PLAY(
		listOf(
			ProviderField("packageName", format = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")),
			/** The JSON file with the key of a service account that may see and manage orders. */
			ProviderField("serviceAccount", secret = true, isFile = true),
		),
	),
	APP_STORE(
		listOf(
			ProviderField("bundleId", format = Regex("[A-Za-z0-9.-]{1,155}")),
			ProviderField("issuerId", format = Regex("[0-9a-fA-F-]{36}")),
			ProviderField("keyId", format = Regex("[A-Z0-9]{10}")),
			/** The .p8 file. */
			ProviderField("privateKey", secret = true, isFile = true),
		),
	),
}
