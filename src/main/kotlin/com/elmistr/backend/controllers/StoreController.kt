package com.elmistr.backend.controllers

import com.elmistr.backend.enums.StorePurchaseStatus
import com.elmistr.backend.enums.StoreType
import com.elmistr.backend.requests.StoreStatusRequest
import com.elmistr.backend.requests.UpdateStoreRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.StorePurchaseResponse
import com.elmistr.backend.responses.StoreResponse
import com.elmistr.backend.responses.StoreSettingsResponse
import com.elmistr.backend.services.StoreAccountService
import com.elmistr.backend.services.StorePurchaseService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import java.util.UUID
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(name = "App stores", description = "Google Play and the App Store, where teachers buy their plans.")
@RestController
@RequestMapping("/api")
class StoreController(private val stores: StoreAccountService, private val purchases: StorePurchaseService) : BaseController() {

	@Operation(summary = "List the stores, and the products that must be in them")
	@GetMapping("/stores")
	@PreAuthorize("hasAuthority('PAYMENT_GATEWAY_READ')")
	fun list(): BaseResponse<StoreSettingsResponse> = ok(stores.list())

	@Operation(summary = "Change the settings of a store", description = "Keys that cannot be read are refused. Whether they work shows at the first purchase.")
	@PatchMapping("/stores/{type}")
	@PreAuthorize("hasAuthority('PAYMENT_GATEWAY_UPDATE')")
	fun update(@PathVariable type: StoreType, @Valid @RequestBody request: UpdateStoreRequest): BaseResponse<StoreResponse> = ok(stores.update(type, request))

	@Operation(summary = "Switch a store on or off", description = "Nothing new can be bought in one that is off. What was bought before still renews and ends.")
	@PutMapping("/stores/{type}/status")
	@PreAuthorize("hasAuthority('PAYMENT_GATEWAY_UPDATE')")
	fun setActive(@PathVariable type: StoreType, @Valid @RequestBody request: StoreStatusRequest): BaseResponse<StoreResponse> = ok(stores.setActive(type, request.active))

	@Operation(summary = "List what teachers bought in the stores", description = "The latest first. With `needsReview=true`, only what was paid without a plan starting or changing. `search` matches part of the name of the teacher.")
	@GetMapping("/store-purchases")
	@PreAuthorize("hasAuthority('PLAN_READ')")
	fun purchases(
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) teacherId: UUID?,
		@RequestParam(required = false) store: StoreType?,
		@RequestParam(required = false) status: StorePurchaseStatus?,
		@RequestParam(required = false) needsReview: Boolean?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<StorePurchaseResponse>> = ok(purchases.list(search, teacherId, store, status, needsReview, page, size))

	@Operation(summary = "Say that a purchase was sorted out", description = "For example because the store gave the money back. This only marks it.")
	@PutMapping("/store-purchases/{id}/reviewed")
	@PreAuthorize("hasAuthority('PLAN_UPDATE')")
	fun markReviewed(@PathVariable id: UUID): BaseResponse<Void> = done { purchases.markReviewed(id) }

	@Operation(summary = "For the stores only: tells that a purchase changed", description = "The whole address is `notificationUrl` in the settings of the store.")
	@SecurityRequirements
	@PostMapping("/store-notifications/{type}/{key}")
	@PreAuthorize("permitAll()")
	fun receive(@PathVariable type: StoreType, @PathVariable key: String, @RequestBody body: String): BaseResponse<Void> = done { purchases.receive(type, key, body) }
}
