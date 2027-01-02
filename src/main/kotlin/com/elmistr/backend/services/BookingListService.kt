package com.elmistr.backend.services

import com.elmistr.backend.entities.Booking
import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.Payment
import com.elmistr.backend.entities.Refund
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.BookingStatus
import com.elmistr.backend.enums.PaidWith
import com.elmistr.backend.enums.PaymentStatus
import com.elmistr.backend.enums.RefundStatus
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.BookingRepository
import com.elmistr.backend.repositories.GroupSlotRepository
import com.elmistr.backend.repositories.OnlinePaymentRepository
import com.elmistr.backend.repositories.PaymentRepository
import com.elmistr.backend.repositories.RefundRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.responses.AskedFor
import com.elmistr.backend.responses.BookableGroup
import com.elmistr.backend.responses.BookingDetailsResponse
import com.elmistr.backend.responses.BookingResponse
import com.elmistr.backend.responses.BookingStudent
import com.elmistr.backend.responses.GroupOption
import com.elmistr.backend.responses.MoneyResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PaidOnline
import com.elmistr.backend.responses.PaymentResponse
import com.elmistr.backend.responses.PersonOption
import com.elmistr.backend.responses.RefundResponse
import com.elmistr.backend.responses.SLOT_ORDER
import com.elmistr.backend.responses.toGroupCenter
import com.elmistr.backend.responses.toResponse
import jakarta.persistence.criteria.CriteriaBuilder
import jakarta.persistence.criteria.Path
import jakarta.persistence.criteria.Predicate
import jakarta.persistence.criteria.Root
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Whose bookings, payments or refunds to list. What is null is not looked at. [search] is part of the name of the student, parent or teacher. */
data class MoneyFilter(val teacherId: UUID? = null, val userId: UUID? = null, val studentId: UUID? = null, val search: String? = null)

/** What parents booked, paid and get back. The same for parents, teachers and admins, who each see their own part. */
@Service
@Transactional(readOnly = true)
class BookingListService(
	private val bookings: BookingRepository,
	private val payments: PaymentRepository,
	private val refunds: RefundRepository,
	private val groups: TeachingGroupRepository,
	private val slots: GroupSlotRepository,
	private val users: UserRepository,
	private val paymentService: PaymentService,
	private val onlinePayments: OnlinePaymentRepository,
) : BaseService() {

	/** The latest first. */
	fun bookings(filter: MoneyFilter, status: BookingStatus?, page: Int, size: Int): PageResponse<BookingResponse> {
		val wanted = Specification<Booking> { booking, _, sql ->
			val saved = booking.get<BookingStatus>("status")
			val answerBy = booking.get<Instant>("answerBy")
			val now = Instant.now()
			val unanswered = saved.`in`(BookingStatus.WAITING, BookingStatus.OFFERED)
			sql.matching(booking, filter, when (status) {
				null -> null
				BookingStatus.WAITING, BookingStatus.OFFERED -> sql.and(sql.equal(saved, status), sql.greaterThan(answerBy, now))
				BookingStatus.NOT_ANSWERED -> sql.or(sql.equal(saved, status), sql.and(unanswered, sql.lessThanOrEqualTo(answerBy, now)))
				else -> sql.equal(saved, status)
			})
		}
		val found = bookings.findAll(wanted, pageOf(page, size, null, emptyMap(), Sort.by(Sort.Direction.DESC, "createdAt")))
		val all = if (found.isEmpty) emptyMap() else payments.findOfBookings(found.map { it.requireId() }.content).groupBy { it.booking.requireId() }
		return found.map { respond(it, all[it.requireId()].orEmpty()) }.toResponse()
	}

	/** Those of others are "not found". */
	fun booking(id: UUID, teacherId: UUID? = null, userId: UUID? = null): BookingDetailsResponse = details(
		bookings.findByIdOrNull(id)?.takeIf { (teacherId == null || it.teacher.id == teacherId) && (userId == null || it.user.id == userId) }.orNotFound(ErrorCode.BOOKING_NOT_FOUND),
	)

	fun details(booking: Booking): BookingDetailsResponse {
		val all = paymentService.of(booking)
		return BookingDetailsResponse(
			respond(booking, all), respond(all), refunds.findByBookingIdOrderById(booking.requireId()).map(::respond), paymentService.unusedSessions(booking),
		)
	}

	/** In order of the day they are due, the latest first. [from] and [to] are the first and last of these days. */
	fun payments(filter: MoneyFilter, status: PaymentStatus?, from: LocalDate?, to: LocalDate?, page: Int, size: Int): PageResponse<PaymentResponse> {
		val wanted = Specification<Payment> { payment, _, sql ->
			val saved = payment.get<PaymentStatus>("status")
			val due = payment.get<LocalDate>("dueDate")
			val today = Season.today()
			sql.matching(
				payment, filter,
				when (status) {
					null -> null
					PaymentStatus.LATE -> sql.and(sql.equal(saved, PaymentStatus.DUE), sql.lessThan(due, today))
					PaymentStatus.DUE -> sql.and(sql.equal(saved, status), sql.greaterThanOrEqualTo(due, today))
					else -> sql.equal(saved, status)
				},
				from?.let { sql.greaterThanOrEqualTo(due, it) }, to?.let { sql.lessThanOrEqualTo(due, it) },
			)
		}
		val found = payments.findAll(wanted, pageOf(page, size, null, emptyMap(), Sort.by(Sort.Direction.DESC, "dueDate")))
		val shown = respond(found.content).associateBy { it.id }
		return found.map { shown.getValue(it.requireId()) }.toResponse()
	}

	/** The latest first. */
	fun refunds(filter: MoneyFilter, status: RefundStatus?, page: Int, size: Int): PageResponse<RefundResponse> {
		val wanted = Specification<Refund> { refund, _, sql -> sql.matching(refund, filter, status?.let { sql.equal(refund.get<RefundStatus>("status"), it) }) }
		return refunds.findAll(wanted, pageOf(page, size, null, emptyMap(), Sort.by(Sort.Direction.DESC, "createdAt"))).map(::respond).toResponse()
	}

	/** With null ids that of all. [from] and [to] only limit what was received and refunded. */
	fun money(teacherId: UUID?, userId: UUID?, from: LocalDate? = null, to: LocalDate? = null): MoneyResponse {
		val start = Season.startOf(from ?: EVER.start)
		val end = Season.startOf((to ?: EVER.endInclusive).plusDays(1))
		val today = Season.today()
		return MoneyResponse(
			payments.sumPaid(teacherId, userId, start, end) ?: 0,
			payments.sumDue(teacherId, userId, EVER.start, today) ?: 0,
			payments.sumDue(teacherId, userId, today.plusDays(1), EVER.endInclusive) ?: 0,
			refunds.sumOpen(teacherId, userId) ?: 0,
			refunds.sumRefunded(teacherId, userId, start, end) ?: 0,
		)
	}

	fun bookable(group: TeachingGroup) = BookableGroup(
		group.requireId(), group.name, group.grade, group.place, group.center?.toGroupCenter(), group.slots.shown(), seatsLeft(group), group.season.endDate,
	)

	/** Without those that are offered to other parents. */
	fun seatsLeft(group: TeachingGroup): Int = maxOf(0, group.seats - group.students.size - bookings.countOffers(group.requireId(), Instant.now()).toInt())

	private fun respond(booking: Booking, all: List<Payment>): BookingResponse {
		val group = booking.groupId?.let { groups.findByIdOrNull(it) }
		val asked = slots.findAllById(booking.slotIds)
		val offered = booking.askedGroupId != booking.groupId && booking.askedPlace.let { place ->
			place != booking.place || booking.askedPrice != booking.price || group?.slots?.map { it.id }?.toSet() != asked.map { it.id }.toSet()
		}
		val open = all.filter { it.status == PaymentStatus.DUE }
		val today = Season.today()
		val status = booking.statusAt(Instant.now())
		return BookingResponse(
			booking.requireId(), status, booking.teacher.toOption(), booking.user.toOption(),
			BookingStudent(booking.kind, booking.studentId, booking.studentName, booking.studentGrade), group?.toOption(), booking.place,
			group?.slots?.shown() ?: asked.shown(), booking.length, booking.sessions, booking.price, booking.total,
			if (offered) AskedFor(booking.askedPlace, asked.shown(), booking.askedSessions, booking.askedPrice, booking.askedTotal) else null,
			booking.teacher.teachingPlaces.find { it.place == booking.place }?.address.takeIf { status == BookingStatus.CONFIRMED },
			booking.note, checkNotNull(booking.createdAt), booking.answerBy, if (status == BookingStatus.NOT_ANSWERED) booking.answerBy else booking.closedAt,
			booking.declineReason, booking.message, booking.suggestedGroupId?.let { groups.findByIdOrNull(it) }?.let(::bookable), booking.firstDate, booking.lastDate,
			all.filter { it.status == PaymentStatus.PAID }.sumOf { it.amount }, open.sumOf { it.amount }, open.any { it.dueDate < today },
			booking.payWith, booking.payBy.takeIf { status == BookingStatus.ACCEPTED }, booking.season.requireId(),
		)
	}

	private fun respond(all: List<Payment>): List<PaymentResponse> {
		val names = users.findAllById(all.mapNotNull { it.markedBy }.toSet()).associateBy { it.requireId() }
		val found = groups.findAllById(all.map { it.groupId }.toSet()).associateBy { it.requireId() }
		val online = all.filter { it.status == PaymentStatus.PAID && it.method == PaidWith.ONLINE }.map { it.requireId() }
			.let { if (it.isEmpty()) emptyMap() else onlinePayments.findPaid(it).associateBy { paid -> paid.payment.requireId() } }
		val today = Season.today()
		return all.map {
			PaymentResponse(
				it.requireId(), it.booking.requireId(), it.teacher.toOption(), it.user.toOption(), PersonOption(it.childId ?: it.user.requireId(), it.studentName),
				found[it.groupId]?.toOption(), it.number, it.sessions, it.missed, it.price, it.amount, it.firstDate, it.lastDate, it.dueDate, it.seatKeptUntil,
				it.shownStatus(today), it.method, it.paidAt, it.markedBy?.let(names::get)?.toOption(),
				online[it.requireId()]?.let { paid -> PaidOnline(paid.way, paid.cardEnding, paid.transactionId) },
			)
		}
	}

	fun respond(refund: Refund) = RefundResponse(
		refund.requireId(), refund.booking.requireId(), refund.teacher.toOption(), refund.user.toOption(), PersonOption(refund.childId ?: refund.user.requireId(), refund.studentName),
		refund.sessions, refund.amount, refund.status, refund.method, checkNotNull(refund.createdAt), refund.refundedAt,
	)

	private fun User.toOption() = PersonOption(requireId(), fullName)
	private fun TeachingGroup.toOption() = GroupOption(requireId(), name)
	private fun Collection<GroupSlot>.shown() = sortedWith(SLOT_ORDER).map { it.toResponse() }

	private fun <T : Any> CriteriaBuilder.matching(row: Root<T>, filter: MoneyFilter, vararg others: Predicate?): Predicate {
		val user = row.get<User>("user")
		val teacher = row.get<User>("teacher")
		val child = row.get<UUID>("childId")
		fun name(person: Path<User>) = concat(concat(person.get("firstName"), " "), person.get<String>("lastName"))
		return and(*listOfNotNull(
			filter.teacherId?.let { equal(teacher.get<UUID>("id"), it) },
			filter.userId?.let { equal(user.get<UUID>("id"), it) },
			filter.studentId?.let { or(equal(child, it), and(isNull(child), equal(user.get<UUID>("id"), it))) },
			filter.search?.trim()?.lowercase()?.ifEmpty { null }?.let { text ->
				or(*listOf(row.get<String>("studentName"), name(user), name(teacher)).map { greaterThan(locate(lower(it), text), 0) }.toTypedArray())
			},
			*others,
		).toTypedArray())
	}

	private companion object {
		val EVER = LocalDate.of(2000, 1, 1)..LocalDate.of(2999, 12, 30)
	}
}
