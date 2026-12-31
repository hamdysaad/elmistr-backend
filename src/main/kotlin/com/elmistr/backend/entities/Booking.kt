package com.elmistr.backend.entities

import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.BookingStatus
import com.elmistr.backend.enums.DeclineReason
import com.elmistr.backend.enums.PaidWith
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** A place that a parent asks for in one of a teacher's own seasons. The price is that of the day it was asked, and never changes. */
@Entity
@Table(name = "bookings")
class Booking(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "teacher_id", nullable = false, updatable = false)
	var teacher: User,
	/** Who asked, and pays. */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	var user: User,
	/** Null when the [user] is the student. */
	@Column(updatable = false)
	var childId: UUID?,
	@Column(nullable = false, updatable = false)
	var studentName: String,
	@Column(updatable = false)
	var studentGrade: String?,
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "season_id", nullable = false, updatable = false)
	var season: Season,
	/** Null while the parent asked for free times, and the teacher has not chosen a group. */
	var groupId: UUID?,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var place: TeachingPlace,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var length: BookingLength,
	@Column(nullable = false)
	var sessions: Int,
	/** Of one session. */
	@Column(nullable = false)
	var price: Int,
	@Column(updatable = false)
	var note: String?,
	/** Until when the teacher can answer, or the parent when it is [BookingStatus.OFFERED]. */
	@Column(nullable = false)
	var answerBy: Instant,
	/** The times that the parent asked for. */
	@ElementCollection
	@CollectionTable(name = "booking_slots", joinColumns = [JoinColumn(name = "booking_id")])
	@Column(name = "slot_id", nullable = false)
	var slotIds: MutableSet<UUID>,
	/** What the parent chose. Later payments can also be made in the other way. */
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var payWith: PaidWith = PaidWith.CASH,
) : AuditedEntity() {
	@Column(nullable = false)
	var total: Int = sessions * price

	@Column(updatable = false)
	var askedGroupId: UUID? = groupId

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var askedPlace: TeachingPlace = place

	@Column(nullable = false, updatable = false)
	var askedSessions: Int = sessions

	@Column(nullable = false, updatable = false)
	var askedPrice: Int = price

	@Column(nullable = false, updatable = false)
	var askedTotal: Int = total

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var status: BookingStatus = BookingStatus.WAITING

	var answeredAt: Instant? = null
	var closedAt: Instant? = null

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	var declineReason: DeclineReason? = null

	/** From the teacher, when declining. */
	var message: String? = null
	var suggestedGroupId: UUID? = null

	/** Of the lessons, once the student is in the group. */
	var firstDate: LocalDate? = null
	var lastDate: LocalDate? = null

	/** Until when the first payment must be made online. The seat is free after that. */
	var payBy: Instant? = null

	val kind: StudentKind get() = if (childId == null) StudentKind.USER else StudentKind.CHILD
	val studentId: UUID get() = childId ?: user.requireId()

	/** One that nobody answered in time closes by itself. */
	fun statusAt(moment: Instant) =
		if ((status == BookingStatus.WAITING || status == BookingStatus.OFFERED) && answerBy <= moment) BookingStatus.NOT_ANSWERED else status

	fun close(status: BookingStatus) {
		this.status = status
		closedAt = now()
	}
}
