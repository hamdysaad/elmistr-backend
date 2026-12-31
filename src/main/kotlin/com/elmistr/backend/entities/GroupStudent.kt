package com.elmistr.backend.entities

import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.StudentKind
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.SQLDelete
import org.hibernate.annotations.SQLRestriction
import org.hibernate.type.SqlTypes
import java.time.LocalDate
import java.util.UUID

/**
 * A seat in a group, taken by either a [user] or a [child]. Deleting one only marks it as left, so the record stays in
 * the database, and it is no longer found here.
 */
@Entity
@Table(name = "group_students")
@SQLDelete(sql = "update group_students set left_at = current_timestamp(6), in_group = null where id = ?")
@SQLRestriction("left_at is null")
class GroupStudent(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "group_id", nullable = false, updatable = false)
	var teachingGroup: TeachingGroup,
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id", updatable = false)
	var user: User?,
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "child_id", updatable = false)
	var child: Child?,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var paysFor: BookingLength = BookingLength.ONE_SESSION,
	/** The teacher says they already received the money. */
	@Column(nullable = false)
	var paidInCash: Boolean = false,
) : AuditedEntity() {
	/** The last day that they have paid for. */
	var paidUntil: LocalDate? = null

	/** Another way of paying, or money that arrives now, is paid from today. */
	fun pay(length: BookingLength, paid: Boolean, today: LocalDate) {
		if (!paid) paidUntil = null
		else if (!paidInCash || length != paysFor) paidUntil = teachingGroup.lastDayPaid(length, today)
		paysFor = length
		paidInCash = paid
	}

	val kind: StudentKind get() = if (child == null) StudentKind.USER else StudentKind.CHILD
	val studentId: UUID get() = child?.requireId() ?: checkNotNull(user).requireId()
	val fullName: String get() = child?.fullName ?: checkNotNull(user).fullName

	/** Null for a user who has not said what they study. */
	val studentGrade: String? get() = if (child == null) user?.grade else child?.grade

	fun isFor(kind: StudentKind, id: UUID) = this.kind == kind && studentId == id
}
