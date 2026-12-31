package com.elmistr.backend.controllers

import com.elmistr.backend.enums.OnlinePaymentStatus
import com.elmistr.backend.enums.PaymentGatewayType
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.OnlinePaymentRow
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.services.MoneyFilter
import com.elmistr.backend.services.OnlinePaymentService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import java.util.UUID
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Online payments", description = "What parents pay teachers through a payment company.")
@RestController
@RequestMapping("/api")
class OnlinePaymentController(private val online: OnlinePaymentService) : BaseController() {

	@Operation(summary = "List the online payments of all parents", description = "Every try, the latest first. With `needsReview=true`, only money that arrived too late or twice, which has to go back to the parent. `search` matches part of the name of the student, parent or teacher.")
	@GetMapping("/online-payments")
	@PreAuthorize("hasAuthority('BOOKING_READ')")
	fun list(
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) teacherId: UUID?,
		@RequestParam(required = false) userId: UUID?,
		@RequestParam(required = false) status: OnlinePaymentStatus?,
		@RequestParam(required = false) needsReview: Boolean?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<OnlinePaymentRow>> = ok(online.list(MoneyFilter(teacherId, userId, null, search), status, needsReview, page, size))

	@Operation(summary = "Say that the money went back", description = "Give it back on the website of the payment company first. This only marks it.")
	@PutMapping("/online-payments/{id}/reviewed")
	@PreAuthorize("hasAuthority('BOOKING_UPDATE')")
	fun markReviewed(@PathVariable id: UUID): BaseResponse<Void> = done { online.markReviewed(id) }

	@Operation(summary = "For payment companies only: tells what happened to a payment", description = "Refused without the right signature.")
	@SecurityRequirements
	@PostMapping("/payments/callbacks/{gateway}")
	@PreAuthorize("permitAll()")
	fun receive(@PathVariable gateway: PaymentGatewayType, @RequestBody body: String, @RequestParam(required = false) hmac: String?): BaseResponse<Void> =
		done { online.receive(gateway, body, hmac) }
}
