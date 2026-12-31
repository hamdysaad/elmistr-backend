package com.elmistr.backend.controllers

import com.elmistr.backend.enums.PayoutStatus
import com.elmistr.backend.requests.CheckPayoutAccountRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PayoutAccountDetails
import com.elmistr.backend.responses.PayoutAccountRow
import com.elmistr.backend.services.PayoutService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import java.util.UUID
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Payout accounts", description = "Where the payment company sends the online money of each teacher.")
@RestController
@RequestMapping("/api/payout-accounts")
class PayoutAccountController(private val payouts: PayoutService) : BaseController() {

	@Operation(summary = "List the accounts of teachers", description = "Those that wait the longest first. `search` matches part of the name of the teacher.")
	@GetMapping
	@PreAuthorize("hasAuthority('PAYOUT_ACCOUNT_READ')")
	fun list(
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) status: PayoutStatus?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<PayoutAccountRow>> = ok(payouts.list(search, status, page, size))

	@Operation(summary = "Get the account of a teacher with its whole number", description = "To register the teacher with the payment company.")
	@GetMapping("/{teacherId}")
	@PreAuthorize("hasAuthority('PAYOUT_ACCOUNT_UPDATE')")
	fun get(@PathVariable teacherId: UUID): BaseResponse<PayoutAccountDetails> = ok(payouts.details(teacherId))

	@Operation(summary = "Approve or refuse the account of a teacher", description = "Also changes an earlier decision. Payments that were started already still go to the number they were started with.")
	@PutMapping("/{teacherId}/check")
	@PreAuthorize("hasAuthority('PAYOUT_ACCOUNT_UPDATE')")
	fun check(@PathVariable teacherId: UUID, @Valid @RequestBody request: CheckPayoutAccountRequest): BaseResponse<PayoutAccountDetails> = ok(payouts.check(teacherId, request))
}
