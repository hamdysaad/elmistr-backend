package com.elmistr.backend.entities

import com.elmistr.backend.enums.Attendance
import com.elmistr.backend.enums.Behavior
import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.HomeworkStatus
import com.elmistr.backend.enums.StudentKind
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.util.UUID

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

	var behaviorNote: String? = null

	/** Of the homework they had for this session. */
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	var homeworkStatus: HomeworkStatus? = null

	var homeworkNote: String? = null

	/** A part of the report, only for the parent of this student. */
	var parentNote: String? = null

	val kind: StudentKind get() = if (childId == null) StudentKind.USER else StudentKind.CHILD
	val studentId: UUID get() = checkNotNull(childId ?: userId)

	fun isFor(kind: StudentKind, id: UUID) = this.kind == kind && studentId == id
}
