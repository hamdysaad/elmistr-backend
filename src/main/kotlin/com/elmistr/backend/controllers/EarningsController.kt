package com.elmistr.backend.controllers

import com.elmistr.backend.enums.BookingStatus
import com.elmistr.backend.enums.OnlinePaymentStatus
import com.elmistr.backend.enums.PaymentStatus
import com.elmistr.backend.enums.RefundStatus
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.requests.AcceptBookingRequest
import com.elmistr.backend.requests.AssignBookingRequest
import com.elmistr.backend.requests.DeclineBookingRequest
import com.elmistr.backend.requests.OfferGroupRequest
import com.elmistr.backend.requests.PayoutAccountRequest
import com.elmistr.backend.requests.RefundedRequest
import com.elmistr.backend.requests.WaysToPayRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.BookingDetailsResponse
import com.elmistr.backend.responses.BookingResponse
import com.elmistr.backend.responses.MoneyResponse
import com.elmistr.backend.responses.OnlinePaymentRow
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PaymentResponse
import com.elmistr.backend.responses.RefundResponse
import com.elmistr.backend.responses.WaysToPayResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.BookingListService
import com.elmistr.backend.services.BookingService
import com.elmistr.backend.services.MoneyFilter
import com.elmistr.backend.services.OnlinePaymentService
import com.elmistr.backend.services.PayoutService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import java.time.LocalDate
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import org.springframework.web.bind.annotation.PutMapping

@Tag(name = "Requests and earnings", description = "For teachers: the requests of parents, which payments arrived and what to give back.")
@RestController
@RequestMapping("/api/me/teacher")
class EarningsController(
	private val bookings: BookingService,
	private val lists: BookingListService,
	private val payouts: PayoutService,
	private val online: OnlinePaymentService,
) : BaseController() {

	@Operation(summary = "List the requests and bookings of parents", description = "The latest first. `search` matches part of the name of the student or parent. `page` starts at 0 and `size` is at most 100.")
	@GetMapping("/bookings")
	@PreAuthorize("hasAuthority('MY_EARNINGS_READ')")
	fun list(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) studentId: UUID?,
		@RequestParam(required = false) status: BookingStatus?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<BookingResponse>> = ok(lists.bookings(MoneyFilter(jwt.userId, null, studentId, search), status, page, size))

	@Operation(summary = "Get a booking with its payments and refunds")
	@GetMapping("/bookings/{id}")
	@PreAuthorize("hasAuthority('MY_EARNINGS_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<BookingDetailsResponse> = ok(lists.booking(id, teacherId = jwt.userId))

	@Operation(summary = "Accept a request", description = "The student joins the group at once and the seat is theirs. The first payment is due at the first lesson. If the parent asked for free times, first make a group with exactly these and send its `groupId`. When my plan is full the request keeps waiting.")
	@PostMapping("/bookings/{id}/accept")
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun accept(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: AcceptBookingRequest): BaseResponse<BookingDetailsResponse> = ok(bookings.accept(jwt.userId, id, request.groupId))

	@Operation(summary = "Offer another group", description = "The parent has 24 hours to agree, and the seat is held until then. The price is that of the offered group.")
	@PostMapping("/bookings/{id}/offer")
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun offer(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: OfferGroupRequest): BaseResponse<BookingDetailsResponse> = ok(bookings.offer(jwt.userId, id, request.groupId))

	@Operation(summary = "Decline a request", description = "The parent sees the reason, the message and the group to ask for instead.")
	@PostMapping("/bookings/{id}/decline")
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun decline(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: DeclineBookingRequest): BaseResponse<BookingDetailsResponse> = ok(bookings.decline(jwt.userId, id, request))

	@Operation(summary = "End a booking", description = "The student leaves the group. Sessions that were paid and not used become a refund, and those that were used and not paid are still to be paid. Removing the student from the group does the same.")
	@PostMapping("/bookings/{id}/end")
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun end(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<BookingDetailsResponse> = ok(bookings.end(jwt.userId, id))

	@Operation(
		summary = "Make a booking for a student in my group",
		description = "For someone I put in the group myself, so that their payments are kept too. It has the price of now and starts with the next lesson. `kind` and `studentId` are those in the group.",
	)
	@PostMapping("/groups/{groupId}/students/{kind}/{studentId}/booking")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun assign(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable groupId: UUID, @PathVariable kind: StudentKind, @PathVariable studentId: UUID,
		@Valid @RequestBody request: AssignBookingRequest,
	): BaseResponse<BookingDetailsResponse> = ok(bookings.assign(jwt.userId, groupId, kind, studentId, request))

	@Operation(summary = "List my payments", description = "In order of the day they are due, the latest first. `from` and `to` are the first and last of these days. `page` starts at 0 and `size` is at most 100.")
	@GetMapping("/payments")
	@PreAuthorize("hasAuthority('MY_EARNINGS_READ')")
	fun payments(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) studentId: UUID?,
		@RequestParam(required = false) status: PaymentStatus?,
		@RequestParam(required = false) from: LocalDate?,
		@RequestParam(required = false) to: LocalDate?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<PaymentResponse>> = ok(lists.payments(MoneyFilter(jwt.userId, null, studentId, search), status, from, to, page, size))

	@Operation(summary = "Get my totals", description = "`from` and `to` only limit what was received and refunded, such as a month.")
	@GetMapping("/payments/totals")
	@PreAuthorize("hasAuthority('MY_EARNINGS_READ')")
	fun totals(@AuthenticationPrincipal jwt: Jwt, @RequestParam(required = false) from: LocalDate?, @RequestParam(required = false) to: LocalDate?): BaseResponse<MoneyResponse> =
		ok(lists.money(jwt.userId, null, from, to))

	@Operation(summary = "Mark a payment as paid", description = "The cash arrived. I and the time are saved with it.")
	@PostMapping("/payments/{id}/paid")
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun markPaid(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<BookingDetailsResponse> = ok(bookings.markPaid(jwt.userId, id))

	@Operation(summary = "Undo that a payment is paid", description = "Not after the student has left.")
	@DeleteMapping("/payments/{id}/paid")
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun undoPaid(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<BookingDetailsResponse> = ok(bookings.undoPaid(jwt.userId, id))

	@Operation(summary = "Give more time for a late payment", description = "The seat is kept for 7 days from today.")
	@PostMapping("/payments/{id}/more-time")
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun moreTime(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<BookingDetailsResponse> = ok(bookings.giveMoreTime(jwt.userId, id))

	@Operation(summary = "Free the seat of a late payment", description = "Only after `seatKeptUntil`. The student leaves the group.")
	@PostMapping("/payments/{id}/free-seat")
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun freeSeat(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<BookingDetailsResponse> = ok(bookings.freeSeat(jwt.userId, id))

	@Operation(summary = "See how parents can pay me")
	@GetMapping("/ways-to-pay")
	@PreAuthorize("hasAuthority('MY_EARNINGS_READ')")
	fun waysToPay(@AuthenticationPrincipal jwt: Jwt): BaseResponse<WaysToPayResponse> = ok(payouts.get(jwt.userId))

	@Operation(summary = "Choose how parents can pay me", description = "At least one must stay on, and `online` needs a checked account. Bookings that were made already stay as they are.")
	@PutMapping("/ways-to-pay")
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun chooseWays(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: WaysToPayRequest): BaseResponse<WaysToPayResponse> = ok(payouts.choose(jwt.userId, request))

	@Operation(summary = "Send the account that gets my online money", description = "An admin registers it with the payment company first. After a change it is checked again, and parents can only pay in cash until then.")
	@PutMapping("/payout-account")
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun sendAccount(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: PayoutAccountRequest): BaseResponse<WaysToPayResponse> = ok(payouts.send(jwt.userId, request))

	@Operation(summary = "List what parents paid me online", description = "The latest first. `amount` is what the parent paid: the payment company takes its fee from it and sends the rest. `page` starts at 0 and `size` is at most 100.")
	@GetMapping("/online-payments")
	@PreAuthorize("hasAuthority('MY_EARNINGS_READ')")
	fun onlinePayments(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<OnlinePaymentRow>> = ok(online.list(MoneyFilter(teacherId = jwt.userId), OnlinePaymentStatus.PAID, false, page, size))

	@Operation(summary = "List what I have to give back", description = "Also what I gave back. The latest first. `page` starts at 0 and `size` is at most 100.")
	@GetMapping("/refunds")
	@PreAuthorize("hasAuthority('MY_EARNINGS_READ')")
	fun refunds(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) status: RefundStatus?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<RefundResponse>> = ok(lists.refunds(MoneyFilter(teacherId = jwt.userId, search = search), status, page, size))

	@Operation(summary = "Mark a refund as paid back", description = "The parent can then say that it did not arrive.")
	@PostMapping("/refunds/{id}/refunded")
	@PreAuthorize("hasAuthority('MY_EARNINGS_UPDATE')")
	fun refunded(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: RefundedRequest): BaseResponse<RefundResponse> =
		ok(bookings.markRefunded(jwt.userId, id, request.method))
}
