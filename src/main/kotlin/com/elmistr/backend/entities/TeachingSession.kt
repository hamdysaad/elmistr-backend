package com.elmistr.backend.entities

import com.elmistr.backend.enums.SessionStatus
import jakarta.persistence.*
import org.hibernate.annotations.SQLRestriction
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** A period a teacher teaches in, such as a school year, with its groups. Those of one teacher never overlap. */
@Entity
@Table(name = "teaching_sessions")
@SQLRestriction(NOT_DELETED)
class TeachingSession(
	@Column(nullable = false, updatable = false)
	var teacherId: UUID,
	@Column(nullable = false)
	var startDate: LocalDate,
	/** The last day, which still belongs to the session. */
	@Column(nullable = false)
	var endDate: LocalDate,
) : KeptEntity() {
	@OneToMany(mappedBy = "session")
	@OrderBy("id")
	var groups: MutableList<TeachingGroup> = mutableListOf()

	fun status(): SessionStatus = if (endDate < today()) SessionStatus.SAVED else SessionStatus.OPEN

	companion object {
		/** Dates and times of sessions are those in Egypt, wherever the server runs. */
		fun today(): LocalDate = LocalDate.now(ZoneId.of("Africa/Cairo"))
	}
}
