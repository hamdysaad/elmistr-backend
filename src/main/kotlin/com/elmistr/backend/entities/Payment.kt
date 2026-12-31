package com.elmistr.backend.entities

import com.elmistr.backend.enums.PaidWith
import com.elmistr.backend.enums.PaymentStatus
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** What a parent has to pay a teacher for a part of a [booking]. */
@Entity
@Table(name = "payments")
class Payment(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "booking_id", nullable = false, updatable = false)
	var booking: Booking,
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "teacher_id", nullable = false, updatable = false)
	var teacher: User,
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	var user: User,
	/** Null when the [user] is the student. */
	@Column(updatable = false)
	var childId: UUID?,
	@Column(nullable = false, updatable = false)
	var studentName: String,
	@Column(nullable = false)
	var groupId: UUID,
	/** Its place among the payments of the booking, from 1. */
	@Column(nullable = false, updatable = false)
	var number: Int,
	@Column(nullable = false)
	var sessions: Int,
	/** Of one session. */
	@Column(nullable = false, updatable = false)
	var price: Int,
	/** Of the lessons it is for. */
	@Column(nullable = false)
	var firstDate: LocalDate,
	@Column(nullable = false)
	var lastDate: LocalDate,
	@Column(nullable = false)
	var dueDate: LocalDate,
) : AuditedEntity() {
	/** Sessions that the student missed before, and that are taken off. */
	@Column(nullable = false)
	var missed: Int = 0

	@Column(nullable = false)
	var amount: Int = sessions * price
		protected set

	/** When the teacher gave more time. */
	var extendedUntil: LocalDate? = null

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var status: PaymentStatus = PaymentStatus.DUE

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var method: PaidWith = booking.payWith

	var paidAt: Instant? = null

	/** Who said that the money arrived. Null when it was paid online. */
	var markedBy: UUID? = null

	/** Until then the seat is kept, even when it is late. */
	val seatKeptUntil: LocalDate get() = extendedUntil ?: dueDate.plusDays(7)

	fun change(sessions: Int, missed: Int) {
		this.sessions = sessions
		this.missed = missed
		amount = (sessions - missed) * price
		status = if (amount == 0) PaymentStatus.NO_CHARGE else PaymentStatus.DUE
	}

	val charged: Int get() = sessions - missed
	val isOpen: Boolean get() = status == PaymentStatus.DUE || status == PaymentStatus.NO_CHARGE

	fun shownStatus(today: LocalDate) = if (status == PaymentStatus.DUE && dueDate < today) PaymentStatus.LATE else status
}
