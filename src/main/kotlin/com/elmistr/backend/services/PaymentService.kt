package com.elmistr.backend.services

import com.elmistr.backend.entities.Booking
import com.elmistr.backend.entities.GroupSession
import com.elmistr.backend.entities.GroupStudent
import com.elmistr.backend.entities.OnlinePayment
import com.elmistr.backend.entities.Payment
import com.elmistr.backend.entities.Refund
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.enums.Attendance
import com.elmistr.backend.enums.BookingStatus
import com.elmistr.backend.enums.PaidWith
import com.elmistr.backend.enums.PaymentStatus
import com.elmistr.backend.enums.RefundMethod
import com.elmistr.backend.enums.RefundStatus
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.BookingRepository
import com.elmistr.backend.repositories.PaymentRepository
import com.elmistr.backend.repositories.RefundRepository
import com.elmistr.backend.repositories.SessionStudentRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.responses.PlannedPayment
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * What parents pay a teacher for a booking, and what the teacher gives back. Only sessions that the student came to are used.
 * One that was missed is taken off the next payment, or stays to be used or refunded. The teacher must always be locked.
 */
@Service
@Transactional
class PaymentService(
	private val payments: PaymentRepository,
	private val refunds: RefundRepository,
	private val bookings: BookingRepository,
	private val attended: SessionStudentRepository,
	private val groups: TeachingGroupRepository,
	private val users: UserRepository,
) : BaseService() {

	fun plan(booking: Booking, planned: List<PlannedPayment>) {
		val groupId = checkNotNull(booking.groupId)
		payments.saveAllAndFlush(planned.map {
			Payment(booking, booking.teacher, booking.user, booking.childId, booking.studentName, groupId, it.number, it.sessions, booking.price, it.firstDate, it.lastDate, it.dueDate)
		})
		update(booking)
	}

	/** The teacher says that the money arrived. */
	fun markPaid(teacherId: UUID, id: UUID): Booking = change(teacherId, id) { payment ->
		if (payment.status != PaymentStatus.DUE) throw ConflictException(ErrorCode.PAYMENT_NOT_DUE)
		payment.status = PaymentStatus.PAID
		payment.method = PaidWith.CASH
		payment.paidAt = now()
		payment.markedBy = teacherId
	}

	/** False when the money of [online] is not needed any more: it was paid already, or the student has left. The teacher must be locked. */
	fun paidOnline(online: OnlinePayment): Boolean {
		val payment = online.payment
		val runs = payment.booking.status.isRunning
		// A session can be missed while the parent is paying. It is then taken off the payment after this one.
		if (!payment.isOpen || (!runs && payment.amount != online.amount)) return false
		payment.change(online.sessions, online.missed)
		payment.status = PaymentStatus.PAID
		payment.method = PaidWith.ONLINE
		payment.paidAt = online.paidAt
		payment.markedBy = null
		payments.flush()
		if (runs) update(payment.booking)
		return true
	}

	/** For one marked by mistake. Not after the student has left, because the refund counts on it. */
	fun undoPaid(teacherId: UUID, id: UUID): Booking = change(teacherId, id) { payment ->
		if (payment.status != PaymentStatus.PAID) throw ConflictException(ErrorCode.PAYMENT_NOT_PAID)
		if (payment.method == PaidWith.ONLINE) throw ConflictException(ErrorCode.PAYMENT_ONLINE)
		if (!payment.booking.status.isRunning && payment.booking.status != BookingStatus.FINISHED) throw ConflictException(ErrorCode.BOOKING_CLOSED)
		payment.status = PaymentStatus.DUE
		payment.method = payment.booking.payWith
		payment.paidAt = null
		payment.markedBy = null
		// The teacher took cash before, so the seat does not depend on paying online any more.
		payment.booking.payBy = null
	}

	fun giveMoreTime(teacherId: UUID, id: UUID): Booking = change(teacherId, id) { payment ->
		requireLate(payment)
		payment.extendedUntil = Season.today().plusDays(DAYS_MORE)
	}

	/** The booking whose seat the teacher may give to someone else. */
	fun requireMayFree(teacherId: UUID, id: UUID): Booking {
		val payment = find(teacherId, id)
		requireLate(payment)
		if (!payment.booking.status.isRunning) throw ConflictException(ErrorCode.BOOKING_CLOSED)
		if (payment.seatKeptUntil >= Season.today()) throw ConflictException(ErrorCode.SEAT_STILL_KEPT)
		return payment.booking
	}

	fun markRefunded(teacherId: UUID, id: UUID, method: RefundMethod): Refund {
		lock(teacherId)
		val refund = refunds.findByIdOrNull(id)?.takeIf { it.teacher.id == teacherId }.orNotFound(ErrorCode.REFUND_NOT_FOUND)
		if (refund.status == RefundStatus.REFUNDED) throw ConflictException(ErrorCode.REFUND_DONE)
		refund.status = RefundStatus.REFUNDED
		refund.method = method
		refund.refundedAt = now()
		return refunds.saveAndFlush(refund)
	}

	/** The parent says whether a refund arrived that the teacher marked. */
	fun confirmRefund(userId: UUID, id: UUID, received: Boolean): Refund {
		lock(refunds.findTeacherId(id).orNotFound(ErrorCode.REFUND_NOT_FOUND))
		val refund = refunds.findByIdOrNull(id)?.takeIf { it.user.id == userId }.orNotFound(ErrorCode.REFUND_NOT_FOUND)
		if (refund.status == RefundStatus.TO_REFUND) throw ConflictException(ErrorCode.REFUND_NOT_DONE)
		refund.status = if (received) RefundStatus.REFUNDED else RefundStatus.NOT_RECEIVED
		return refunds.saveAndFlush(refund)
	}

	/** The booking with which the student is in the group. Null for one that the teacher added without a booking. */
	fun bookingOf(group: TeachingGroup, studentId: UUID): Booking? =
		bookings.findOfStudent(group.teacher.requireId(), group.season.requireId(), studentId).find { it.groupId == group.id && it.status.isRunning }

	/** Before the way of paying is changed by hand. */
	fun requireNoBooking(group: TeachingGroup, studentId: UUID) {
		if (group.id != null && bookingOf(group, studentId) != null) throw ConflictException(ErrorCode.STUDENT_HAS_BOOKING)
	}

	/** The payments stay the same, so the other group must cost the same and meet as often. */
	fun studentMoves(from: TeachingGroup, to: TeachingGroup, studentId: UUID) {
		val booking = bookingOf(from, studentId) ?: return
		if (from.place != to.place || from.grade != to.grade || from.slots.count { it.onlyOn == null } != to.slots.count { it.onlyOn == null }) {
			throw ConflictException(ErrorCode.BOOKING_OTHER_PRICE)
		}
		booking.groupId = to.requireId()
		of(booking).filter { it.isOpen }.forEach { it.groupId = to.requireId() }
	}

	/** Sessions that were paid but not used are refunded, and those that were used but not paid are still to be paid. */
	fun studentLeft(group: TeachingGroup, studentId: UUID, status: BookingStatus = BookingStatus.ENDED) {
		bookingOf(group, studentId)?.let { close(it, status) }
	}

	fun close(booking: Booking, status: BookingStatus) {
		val all = of(booking)
		val balance = all.filter { it.status == PaymentStatus.PAID }.sumOf { it.charged } - held(booking).count { it.attendance != Attendance.ABSENT }
		val open = all.filter { it.isOpen }
		val owed = open.firstOrNull()?.takeIf { balance < 0 }
		owed?.change(-balance, 0)
		(open - setOfNotNull(owed)).forEach { it.status = PaymentStatus.CANCELLED }
		if (balance > 0) {
			refunds.save(Refund(booking, booking.teacher, booking.user, booking.childId, booking.studentName, balance, balance * booking.price))
		}
		booking.close(status)
		bookings.flush()
	}

	/** After a session has ended, or its attendance was corrected. */
	fun sessionChanged(session: GroupSession) {
		val group = session.teachingGroup
		if (group.season.teacherId == null) return
		for (student in session.students) {
			bookings.findOfStudent(group.teacher.requireId(), group.season.requireId(), student.studentId)
				.find { (it.status.isRunning || it.status == BookingStatus.FINISHED) && checkNotNull(it.firstDate) <= session.sessionDate }?.let(::update)
		}
	}

	/** Paid sessions that the student missed, when there are not enough lessons left and no payment to take them off. */
	fun unusedSessions(booking: Booking): Int {
		if (!booking.status.isRunning) return 0
		val all = of(booking)
		val group = groupOf(booking) ?: return 0
		val paid = all.filter { it.status == PaymentStatus.PAID }.ifEmpty { return 0 }
		val held = held(booking)
		val from = if (held.any { it.date == Season.today() }) Season.today().plusDays(1) else Season.today()
		val until = if (booking.length.weeks == null) booking.season.endDate else paid.maxOf { it.lastDate }
		val balance = paid.sumOf { it.charged } - held.count { it.attendance != Attendance.ABSENT } - all.filter { it.isOpen }.sumOf { it.missed }
		return maxOf(0, balance - LessonSchedule.lessons(group.slots, booking.season, maxOf(from, checkNotNull(booking.firstDate)), until).size)
	}

	fun of(booking: Booking): List<Payment> = payments.findOfBookings(listOf(booking.requireId()))

	/** Works out what is still to be paid, and which sessions the student has paid for. */
	private fun update(booking: Booking) {
		val all = of(booking)
		val held = held(booking)
		if (booking.length.weeks != null) {
			var missed = held.count { it.attendance == Attendance.ABSENT } - all.filter { it.status == PaymentStatus.PAID }.sumOf { it.missed }
			for (payment in all.filter { it.isOpen }) {
				val less = missed.coerceIn(0, payment.sessions)
				payment.change(payment.sessions, less)
				missed -= less
			}
		}
		val paid = all.filter { it.status == PaymentStatus.PAID }
		val used = held.count { it.attendance != Attendance.ABSENT }
		val left = paid.sumOf { it.charged } - used
		val finished = used > 0 && left <= 0 && all.none { it.status == PaymentStatus.DUE } &&
			(booking.length.weeks == null || checkNotNull(booking.lastDate) <= Season.today())
		booking.status = if (finished) BookingStatus.FINISHED else if (paid.isEmpty()) BookingStatus.ACCEPTED else BookingStatus.CONFIRMED
		booking.closedAt = if (finished) booking.closedAt ?: now() else null
		val group = groupOf(booking)
		group?.students?.find { it.isFor(booking.kind, booking.studentId) }?.let { show(it, booking, paid, left, group) }
		payments.flush()
	}

	/** The seat has a copy, because the plan of the teacher lets groups finish what is paid. */
	private fun show(seat: GroupStudent, booking: Booking, paid: List<Payment>, left: Int, group: TeachingGroup) {
		seat.paysFor = booking.length
		seat.paidInCash = paid.isNotEmpty()
		val next = maxOf(Season.today(), checkNotNull(booking.firstDate))
		seat.paidUntil = if (booking.length.weeks != null) paid.maxOfOrNull { it.lastDate }
		// A missed session is used later than planned.
		else if (left <= 0) null else LessonSchedule.lessons(group.slots, booking.season, next, booking.season.endDate).take(left).lastOrNull()
	}

	private fun change(teacherId: UUID, id: UUID, change: (Payment) -> Unit): Booking {
		val payment = find(teacherId, id)
		change(payment)
		payments.flush()
		// What is paid after the student has left changes nothing else.
		if (payment.booking.status.isRunning || payment.booking.status == BookingStatus.FINISHED) update(payment.booking)
		return payment.booking
	}

	private fun find(teacherId: UUID, id: UUID): Payment {
		lock(teacherId)
		return payments.findByIdOrNull(id)?.takeIf { it.teacher.id == teacherId }.orNotFound(ErrorCode.PAYMENT_NOT_FOUND)
	}

	private fun requireLate(payment: Payment) {
		if (payment.shownStatus(Season.today()) != PaymentStatus.LATE) throw ConflictException(ErrorCode.PAYMENT_NOT_LATE)
	}

	/** From the first lesson of the booking until that of the next one. */
	private fun held(booking: Booking): List<SessionStudentRepository.HeldSession> {
		val teacherId = booking.teacher.requireId()
		val seasonId = booking.season.requireId()
		val first = booking.firstDate ?: return emptyList()
		val next: LocalDate? = bookings.findOfStudent(teacherId, seasonId, booking.studentId)
			.filter { it !== booking && it.firstDate != null && it.requireId() > booking.requireId() }.mapNotNull { it.firstDate }.minOrNull()
		return attended.findHeld(teacherId, seasonId, booking.studentId).filter { it.date >= first && (next == null || it.date < next) }
	}

	private fun groupOf(booking: Booking): TeachingGroup? = booking.groupId?.let { groups.findByIdOrNull(it) }
	private fun lock(teacherId: UUID) = users.findLockedById(teacherId).orNotFound(ErrorCode.USER_NOT_FOUND)

	/** As precise as the database. */
	private fun now(): Instant = Instant.now().truncatedTo(ChronoUnit.MICROS)

	private companion object {
		const val DAYS_MORE = 7L
	}
}
