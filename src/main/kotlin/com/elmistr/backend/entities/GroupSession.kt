package com.elmistr.backend.entities

import com.elmistr.backend.enums.SessionStatus
import jakarta.persistence.*
import org.hibernate.annotations.SQLRestriction
import java.time.Instant
import java.time.LocalDate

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
