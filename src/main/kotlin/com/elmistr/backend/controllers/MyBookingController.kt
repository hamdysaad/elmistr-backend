package com.elmistr.backend.controllers

import com.elmistr.backend.enums.BookingStatus
import com.elmistr.backend.enums.PaymentMethod
import com.elmistr.backend.enums.PaymentStatus
import com.elmistr.backend.enums.RefundStatus
import com.elmistr.backend.requests.BookingRequest
import com.elmistr.backend.requests.PayOnlineRequest
import com.elmistr.backend.requests.RefundReceivedRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.BookingDetailsResponse
import com.elmistr.backend.responses.BookingOptionsResponse
import com.elmistr.backend.responses.BookingQuoteResponse
import com.elmistr.backend.responses.BookingResponse
import com.elmistr.backend.responses.MoneyResponse
import com.elmistr.backend.responses.OnlinePaymentResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PaymentResponse
import com.elmistr.backend.responses.RefundResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.BookingListService
import com.elmistr.backend.services.BookingService
import com.elmistr.backend.services.MoneyFilter
import com.elmistr.backend.services.OnlinePaymentService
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

@Tag(name = "My bookings", description = "For parents: asking a teacher for a place, and what is paid and refunded, in cash or online.")
@RestController
@RequestMapping("/api/me")
class MyBookingController(private val bookings: BookingService, private val lists: BookingListService, private val online: OnlinePaymentService) : BaseController() {

	@Operation(summary = "See what a teacher offers", description = "The groups for the grade of the student, the free times and the prices. Without `childId` I am the student.")
	@GetMapping("/bookings/options/{teacherId}")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun options(@AuthenticationPrincipal jwt: Jwt, @PathVariable teacherId: UUID, @RequestParam(required = false) childId: UUID?): BaseResponse<BookingOptionsResponse> =
		ok(bookings.options(jwt.userId, teacherId, childId))

	@Operation(summary = "See what a booking would cost", description = "Saves nothing. Gives the same errors as sending it. The dates are as if it started tomorrow.")
	@PostMapping("/bookings/quote")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun quote(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: BookingRequest): BaseResponse<BookingQuoteResponse> = ok(bookings.quote(jwt.userId, request))

	@Operation(
		summary = "Ask for a booking",
		description = "The teacher has 24 hours to answer, but never longer than until the first lesson. The price stays that of now. " +
			"A student has one open booking with each teacher in a season.",
	)
	@PostMapping("/bookings")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_BOOKINGS_UPDATE')")
	fun request(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: BookingRequest): BaseResponse<BookingDetailsResponse> = ok(bookings.request(jwt.userId, request))

	@Operation(summary = "List my bookings", description = "The latest first. `studentId` is that of a child, or mine. `page` starts at 0 and `size` is at most 100.")
	@GetMapping("/bookings")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun list(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) studentId: UUID?,
		@RequestParam(required = false) status: BookingStatus?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<BookingResponse>> = ok(lists.bookings(MoneyFilter(userId = jwt.userId, studentId = studentId), status, page, size))

	@Operation(summary = "Get one of my bookings with its payments and refunds")
	@GetMapping("/bookings/{id}")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<BookingDetailsResponse> = ok(lists.booking(id, userId = jwt.userId))

	@Operation(summary = "Accept the group that the teacher offered", description = "Only while the booking is `OFFERED`. To refuse it, cancel the booking.")
	@PostMapping("/bookings/{id}/accept-offer")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_UPDATE')")
	fun acceptOffer(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<BookingDetailsResponse> = ok(bookings.acceptOffer(jwt.userId, id))

	@Operation(summary = "Cancel a booking", description = "Only before the first payment. If the student was already in the group, they leave it. Lessons they came to are still to be paid.")
	@PostMapping("/bookings/{id}/cancel")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_UPDATE')")
	fun cancel(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<BookingDetailsResponse> = ok(bookings.cancel(jwt.userId, id))

	@Operation(summary = "List my payments", description = "In order of the day they are due, the latest first. `from` and `to` are the first and last of these days. `page` starts at 0 and `size` is at most 100.")
	@GetMapping("/payments")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun payments(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) studentId: UUID?,
		@RequestParam(required = false) status: PaymentStatus?,
		@RequestParam(required = false) from: LocalDate?,
		@RequestParam(required = false) to: LocalDate?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<PaymentResponse>> = ok(lists.payments(MoneyFilter(userId = jwt.userId, studentId = studentId), status, from, to, page, size))

	@Operation(summary = "List the ways to pay online", description = "Empty when nobody can pay online now.")
	@GetMapping("/payments/ways")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun waysToPay(): BaseResponse<List<PaymentMethod>> = ok(online.methods())

	@Operation(
		summary = "Pay a payment online",
		description = "Open `checkoutUrl` in a browser. When it reaches `/payment-done`, close the browser and ask for this online payment again until it is not `PENDING`. " +
			"Also for a booking that began in cash, when the teacher takes online payments. Asking again gives the same page while it still works.",
	)
	@PostMapping("/payments/{id}/online")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_BOOKINGS_UPDATE')")
	fun payOnline(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: PayOnlineRequest): BaseResponse<OnlinePaymentResponse> =
		ok(online.start(jwt.userId, id, request.way))

	@Operation(summary = "Get an online payment", description = "A card that was refused leaves it `PENDING`, because the page can be used again.")
	@GetMapping("/online-payments/{id}")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun onlinePayment(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<OnlinePaymentResponse> = ok(online.get(jwt.userId, id))

	@Operation(summary = "Get my totals", description = "`received` is what I paid. `from` and `to` only limit what was paid and refunded.")
	@GetMapping("/payments/totals")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun totals(@AuthenticationPrincipal jwt: Jwt, @RequestParam(required = false) from: LocalDate?, @RequestParam(required = false) to: LocalDate?): BaseResponse<MoneyResponse> =
		ok(lists.money(null, jwt.userId, from, to))

	@Operation(summary = "List my refunds", description = "The latest first. `page` starts at 0 and `size` is at most 100.")
	@GetMapping("/refunds")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun refunds(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) status: RefundStatus?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<RefundResponse>> = ok(lists.refunds(MoneyFilter(userId = jwt.userId), status, page, size))

	@Operation(summary = "Say whether a refund arrived", description = "Only after the teacher marked it as paid back. With `received` false the teacher sees that it did not arrive, and with true it is settled.")
	@PutMapping("/refunds/{id}")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_UPDATE')")
	fun refund(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: RefundReceivedRequest): BaseResponse<RefundResponse> =
		ok(bookings.confirmRefund(jwt.userId, id, request.received))
}
