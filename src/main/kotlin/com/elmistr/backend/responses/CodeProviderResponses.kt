package com.elmistr.backend.responses

import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.enums.OtpProvider
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

data class CodeSettingsResponse(
	@field:Schema(description = "The server has a fixed code for development, so nothing is sent whatever is switched on")
	val fixedCode: Boolean,
	@field:Schema(description = "In the order in which they are tried")
	val channels: List<CodeChannelResponse>,
)

data class CodeChannelResponse(
	val channel: OtpChannel,
	@field:Schema(description = "When off, no code goes by this channel, whatever its providers")
	val active: Boolean,
	@field:Schema(description = "No provider is switched on here, so the settings of the server for this channel are used")
	val usesServerSettings: Boolean,
	@field:Schema(description = "In the order in which they are tried")
	val providers: List<CodeProviderResponse>,
)

data class CodeProviderFieldResponse(val name: String, val secret: Boolean, val required: Boolean)

data class CodeProviderResponse(
	val id: UUID,
	val type: OtpProvider,
	val active: Boolean,
	@field:Schema(description = "False while its details are missing. It cannot be switched on then")
	val ready: Boolean,
	val fields: List<CodeProviderFieldResponse>,
	@field:Schema(description = "Without the secrets, which are never sent back")
	val settings: Map<String, String>,
	val lastSentAt: Instant?,
	val lastFailedAt: Instant?,
	@field:Schema(description = "What went wrong at `lastFailedAt`")
	val lastError: String?,
)

data class CodeProviderTestResponse(
	@field:Schema(description = "Whether the provider accepted the message. It may still fail to arrive")
	val sent: Boolean,
	@field:Schema(description = "The answer of the provider when it refused")
	val error: String?,
)
