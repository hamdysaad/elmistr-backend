package com.elmistr.backend.entities

import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.TeachingPlace
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.util.UUID

/** What one session costs for a grade at a place, in whole EGP. It is lower when more is booked at once. */
@Entity
@Table(name = "teacher_prices")
class TeacherPrice(
	@Column(nullable = false)
	var userId: UUID,
	/** The code of a [Grade]. */
	@Column(nullable = false)
	var grade: String,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var place: TeachingPlace,
	@Column(nullable = false)
	var oneSession: Int,
	@Column(nullable = false)
	var severalSessions: Int,
	@Column(nullable = false)
	var term: Int,
	@Column(nullable = false)
	var fullYear: Int,
) : AuditedEntity() {
	fun of(length: BookingLength) = when (length) {
		BookingLength.ONE_SESSION -> oneSession
		BookingLength.SEVERAL_SESSIONS -> severalSessions
		BookingLength.TERM -> term
		BookingLength.FULL_YEAR -> fullYear
	}
}
