package com.elmistr.backend.entities

import com.elmistr.backend.enums.Attendance
import com.elmistr.backend.enums.Behavior
import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.SessionStatus
import com.elmistr.backend.enums.StudentKind
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.SQLRestriction
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * One lesson of a group, which its teacher starts and ends. The time is that of the slot on that day, so it stays right
 * when the slots of the group change.
 */
@Entity
@Table(name = "group_sessions")
@SQLRestriction(NOT_DELETED)
class GroupSession(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "group_id", nullable = false, updatable = false)
	var teachingGroup: TeachingGroup,
	/** In Egypt. */
	@Column(nullable = false, updatable = false)
	var sessionDate: LocalDate,
	/** After midnight, in Egypt. */
	@Column(nullable = false, updatable = false)
	var startMinute: Int,
	@Column(nullable = false, updatable = false)
	var minutes: Int,
	@Column(nullable = false, updatable = false)
	var startedAt: Instant,
	var endedAt: Instant? = null,
) : KeptEntity() {
	var quizTitle: String? = null

	/** What the lesson covered. */
	var topic: String? = null
	var homework: String? = null
	var homeworkDue: LocalDate? = null

	/** When the parents first got the report. Until then they do not see the marks and behavior either. */
	var reportSentAt: Instant? = null

	@OneToMany(mappedBy = "session", cascade = [CascadeType.ALL])
	@OrderBy("fullName, id")
	var students: MutableList<SessionStudent> = mutableListOf()

	fun status(): SessionStatus = if (endedAt == null) SessionStatus.RUNNING else SessionStatus.ENDED

	/** With the [price] of now. */
	fun add(seat: GroupStudent, price: Int?): SessionStudent =
		SessionStudent(this, seat.user?.requireId(), seat.child?.requireId(), seat.fullName, seat.paysFor, price).also { students += it }
}

/**
 * A student who was expected in a [session]. It has the name of that day and only the ids of the user or child, so it can
 * still be read after they are deleted.
 */
@Entity
@Table(name = "session_students")
class SessionStudent(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "session_id", nullable = false, updatable = false)
	var session: GroupSession,
	@Column(updatable = false)
	var userId: UUID?,
	@Column(updatable = false)
	var childId: UUID?,
	@Column(nullable = false)
	var fullName: String,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var paysFor: BookingLength,
	/** EGP. Null when the teacher had no price for the group. */
	var pricePerSession: Int?,
	/** Null until the teacher takes attendance. */
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	var attendance: Attendance? = null,
	/** For the teacher, not shown to parents. */
	var note: String? = null,
) : AuditedEntity() {
	/** Of the quiz, 0 to 10. Null without one. */
	var mark: Int? = null

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	var behavior: Behavior? = null

	/** A part of the report, only for the parent of this student. */
	var parentNote: String? = null

	val kind: StudentKind get() = if (childId == null) StudentKind.USER else StudentKind.CHILD
	val studentId: UUID get() = checkNotNull(childId ?: userId)

	fun isFor(kind: StudentKind, id: UUID) = this.kind == kind && studentId == id
}
