package com.elmistr.backend.requests

import jakarta.validation.constraints.Size
import java.util.UUID

/** The fields that `fields` lists for this gateway. Those left out are not changed. An empty text removes an optional one, and keeps a secret. */
data class UpdatePaymentGatewayRequest(
	@field:Size(max = 20, message = "{validation.max}")
	val settings: Map<String, String>,
)

data class PaymentGatewayStatusRequest(val active: Boolean)

/** The id of every gateway once, the first to try first. */
data class PaymentGatewayOrderRequest(val gateways: List<UUID>)
