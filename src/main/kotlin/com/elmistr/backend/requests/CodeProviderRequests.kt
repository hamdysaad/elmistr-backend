package com.elmistr.backend.requests

import com.elmistr.backend.enums.OtpChannel
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

/** The fields that `fields` lists for this provider. Those left out are not changed. An empty text removes an optional one, and keeps a secret. */
data class UpdateCodeProviderRequest(
	@field:Size(max = 20, message = "{validation.max}")
	val settings: Map<String, String>,
)

data class CodeProviderStatusRequest(val active: Boolean)

/** Every channel once, the first to try first. */
data class CodeChannelOrderRequest(val channels: List<OtpChannel>)

/** The ids of every provider of the channel once, the first to try first. */
data class CodeProviderOrderRequest(val providers: List<UUID>)

data class TestCodeProviderRequest(
	/** A phone number, or an email address for a provider of emails. */
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 254, message = "{validation.max}")
	val to: String,
)
