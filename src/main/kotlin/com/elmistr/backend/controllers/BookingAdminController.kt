package com.elmistr.backend.controllers

import com.elmistr.backend.enums.BookingStatus
import com.elmistr.backend.enums.PaymentStatus
import com.elmistr.backend.enums.RefundStatus
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.BookingDetailsResponse
import com.elmistr.backend.responses.BookingResponse
import com.elmistr.backend.responses.MoneyResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PaymentResponse
import com.elmistr.backend.responses.RefundResponse
import com.elmistr.backend.services.BookingListService
import com.elmistr.backend.services.MoneyFilter
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import java.time.LocalDate
import java.util.UUID

@Tag(name = "Bookings and payments", description = "For admins: what parents booked with all teachers, and paid. Only teachers mark payments and refunds.")
@RestController
@RequestMapping("/api")
class BookingAdminController(private val lists: BookingListService) : BaseController() {

	@Operation(summary = "List the bookings of all parents", description = "The latest first. `search` matches part of the name of the student, parent or teacher, and `userId` is the parent. `page` starts at 0 and `size` is at most 100.")
	@GetMapping("/bookings")
	@PreAuthorize("hasAuthority('BOOKING_READ')")
	fun bookings(
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) teacherId: UUID?,
		@RequestParam(required = false) userId: UUID?,
		@RequestParam(required = false) status: BookingStatus?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<BookingResponse>> = ok(lists.bookings(MoneyFilter(teacherId, userId, null, search), status, page, size))

	@Operation(summary = "Get a booking with its payments and refunds")
	@GetMapping("/bookings/{id}")
	@PreAuthorize("hasAuthority('BOOKING_READ')")
	fun booking(@PathVariable id: UUID): BaseResponse<BookingDetailsResponse> = ok(lists.booking(id))

	@Operation(summary = "List all payments", description = "In order of the day they are due, the latest first. `from` and `to` are the first and last of these days. `search` matches part of the name of the student, parent or teacher, and `userId` is the parent. `page` starts at 0 and `size` is at most 100.")
	@GetMapping("/payments")
	@PreAuthorize("hasAuthority('BOOKING_READ')")
	fun payments(
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) teacherId: UUID?,
		@RequestParam(required = false) userId: UUID?,
		@RequestParam(required = false) status: PaymentStatus?,
		@RequestParam(required = false) from: LocalDate?,
		@RequestParam(required = false) to: LocalDate?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<PaymentResponse>> = ok(lists.payments(MoneyFilter(teacherId, userId, null, search), status, from, to, page, size))

	@Operation(summary = "Get the totals of everyone, of one teacher or of one parent", description = "`from` and `to` only limit what was received and refunded.")
	@GetMapping("/payments/totals")
	@PreAuthorize("hasAuthority('BOOKING_READ')")
	fun totals(
		@RequestParam(required = false) teacherId: UUID?,
		@RequestParam(required = false) userId: UUID?,
		@RequestParam(required = false) from: LocalDate?,
		@RequestParam(required = false) to: LocalDate?,
	): BaseResponse<MoneyResponse> = ok(lists.money(teacherId, userId, from, to))

	@Operation(summary = "List all refunds", description = "The latest first. `search` matches part of the name of the student, parent or teacher, and `userId` is the parent. `page` starts at 0 and `size` is at most 100.")
	@GetMapping("/refunds")
	@PreAuthorize("hasAuthority('BOOKING_READ')")
	fun refunds(
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) teacherId: UUID?,
		@RequestParam(required = false) userId: UUID?,
		@RequestParam(required = false) status: RefundStatus?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<RefundResponse>> = ok(lists.refunds(MoneyFilter(teacherId, userId, null, search), status, page, size))
}
