package com.elmistr.backend.controllers

import com.elmistr.backend.requests.PaymentGatewayOrderRequest
import com.elmistr.backend.requests.PaymentGatewayStatusRequest
import com.elmistr.backend.requests.UpdatePaymentGatewayRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.PaymentGatewayResponse
import com.elmistr.backend.responses.PaymentSettingsResponse
import com.elmistr.backend.services.PaymentGatewayService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Tag(name = "Payment gateways", description = "The companies that will take the online payments of parents. Nothing is paid through them yet.")
@RestController
@RequestMapping("/api/payment-gateways")
class PaymentGatewayController(private val gateways: PaymentGatewayService) : BaseController() {

	@Operation(summary = "List the payment gateways", description = "A payment goes to the first that is switched on and can do the way of paying. When that fails, the next is tried.")
	@GetMapping
	@PreAuthorize("hasAuthority('PAYMENT_GATEWAY_READ')")
	fun list(): BaseResponse<PaymentSettingsResponse> = ok(gateways.list())

	@Operation(summary = "Change the order of the gateways", description = "Send every gateway once, the first to try first.")
	@PutMapping("/order")
	@PreAuthorize("hasAuthority('PAYMENT_GATEWAY_UPDATE')")
	fun reorder(@Valid @RequestBody request: PaymentGatewayOrderRequest): BaseResponse<PaymentSettingsResponse> = ok(gateways.reorder(request.gateways))

	@Operation(summary = "Change the settings of a gateway", description = "Fields left out are not changed. An empty secret keeps the saved one.")
	@PatchMapping("/{id}")
	@PreAuthorize("hasAuthority('PAYMENT_GATEWAY_UPDATE')")
	fun update(@PathVariable id: UUID, @Valid @RequestBody request: UpdatePaymentGatewayRequest): BaseResponse<PaymentGatewayResponse> =
		ok(gateways.update(id, request.settings))

	@Operation(summary = "Switch a gateway on or off", description = "One that is off takes no new payments. Those that were started can still be paid.")
	@PutMapping("/{id}/status")
	@PreAuthorize("hasAuthority('PAYMENT_GATEWAY_UPDATE')")
	fun setActive(@PathVariable id: UUID, @Valid @RequestBody request: PaymentGatewayStatusRequest): BaseResponse<PaymentGatewayResponse> =
		ok(gateways.setActive(id, request.active))
}
