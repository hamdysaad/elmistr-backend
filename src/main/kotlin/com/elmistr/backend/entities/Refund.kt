package com.elmistr.backend.entities

import com.elmistr.backend.enums.RefundMethod
import com.elmistr.backend.enums.RefundStatus
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.util.UUID

/** What a teacher has to give back: the sessions that were paid but not used when the student left. */
@Entity
@Table(name = "refunds")
class Refund(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "booking_id", nullable = false, updatable = false)
	var booking: Booking,
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "teacher_id", nullable = false, updatable = false)
	var teacher: User,
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	var user: User,
	@Column(updatable = false)
	var childId: UUID?,
	@Column(nullable = false, updatable = false)
	var studentName: String,
	@Column(nullable = false, updatable = false)
	var sessions: Int,
	@Column(nullable = false, updatable = false)
	var amount: Int,
) : AuditedEntity() {
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var status: RefundStatus = RefundStatus.TO_REFUND

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	var method: RefundMethod? = null
	var refundedAt: Instant? = null
}
