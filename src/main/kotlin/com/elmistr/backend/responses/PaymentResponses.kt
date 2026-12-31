package com.elmistr.backend.responses

import com.elmistr.backend.enums.PaymentGatewayType
import com.elmistr.backend.enums.PaymentMethod
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

data class PaymentSettingsResponse(
	@field:Schema(description = "False while the server does not know its own address (`PUBLIC_URL`). Gateways could then not tell it about payments, so nobody can pay")
	val canReceive: Boolean,
	@field:Schema(description = "In the order in which they are tried")
	val gateways: List<PaymentGatewayResponse>,
)

data class PaymentGatewayResponse(
	val id: UUID,
	val type: PaymentGatewayType,
	val active: Boolean,
	@field:Schema(description = "False while its details are missing. It cannot be switched on then")
	val ready: Boolean,
	@field:Schema(description = "Its keys are for testing, so no real money is paid")
	val testMode: Boolean,
	@field:Schema(description = "The ways of paying that it is set up for")
	val methods: List<PaymentMethod>,
	val fields: List<CodeProviderFieldResponse>,
	@field:Schema(description = "Without the secrets, which are never sent back")
	val settings: Map<String, String>,
	val lastUsedAt: Instant?,
	val lastFailedAt: Instant?,
	@field:Schema(description = "What went wrong at `lastFailedAt`")
	val lastError: String?,
)
