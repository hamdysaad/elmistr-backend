package com.elmistr.backend.entities

import com.elmistr.backend.enums.ProviderField

/** Our account at another company, with the settings that an admin enters. `ProviderSettings` reads and writes them. */
interface ProviderAccount {
	val fields: List<ProviderField>
	/** JSON, without the secrets. */
	var settings: String
	/** Encrypted JSON. */
	var secrets: String
}
