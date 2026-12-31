package com.elmistr.backend.requests

import com.elmistr.backend.enums.StoreType
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class UpdateStoreRequest(
	@field:Schema(description = "By the name of each field. Those left out are not changed, and an empty secret keeps the saved one")
	val settings: Map<String, String> = emptyMap(),
	@field:Schema(description = "Whether purchases without real money count. Left out means that it stays as it is")
	val allowsTests: Boolean? = null,
)

data class StoreStatusRequest(val active: Boolean)

data class ConfirmPurchaseRequest(
	val store: StoreType,
	@field:NotBlank(message = "{validation.required}")
	@field:Size(max = 100, message = "{validation.max}")
	val productId: String,
	@field:NotBlank(message = "{validation.required}")
	@field:Size(max = 500, message = "{validation.max}")
	@field:Schema(description = "From the store: the `purchaseToken` of Google Play, or the transaction ID of the App Store")
	val token: String,
)
