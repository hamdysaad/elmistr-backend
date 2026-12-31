package com.elmistr.backend.entities

import com.elmistr.backend.enums.SeasonStatus
import jakarta.persistence.*
import org.hibernate.annotations.SQLRestriction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** A period, such as a school year, with its groups. It belongs to a teacher or to a center, and those of one owner never overlap. */
@Entity
@Table(name = "seasons")
@SQLRestriction(NOT_DELETED)
class Season(
	/** Null when it belongs to a [center]. Who teaches a group is in [TeachingGroup.teacher]. */
	@Column(updatable = false)
	var teacherId: UUID?,
	@Column(nullable = false)
	var startDate: LocalDate,
	/** The last day, which still belongs to the season. */
	@Column(nullable = false)
	var endDate: LocalDate,
	/** Null when it belongs to a teacher. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "center_id", updatable = false)
	var center: Center? = null,
) : KeptEntity() {
	@OneToMany(mappedBy = "season")
	@OrderBy("id")
	var groups: MutableList<TeachingGroup> = mutableListOf()

	fun groupsOf(teacherId: UUID): List<TeachingGroup> = groups.filter { it.teacher.id == teacherId }

	fun status(): SeasonStatus = if (endDate < today()) SeasonStatus.SAVED else SeasonStatus.OPEN

	companion object {
		/** Dates and times of seasons are those in Egypt, wherever the server runs. */
		private val EGYPT = ZoneId.of("Africa/Cairo")

		fun today(): LocalDate = LocalDate.now(EGYPT)
		fun startOf(day: LocalDate): Instant = day.atStartOfDay(EGYPT).toInstant()
		fun momentOf(day: LocalDate, minute: Int): Instant = day.atTime(minute / 60, minute % 60).atZone(EGYPT).toInstant()
		fun dayOf(moment: Instant): LocalDate = moment.atZone(EGYPT).toLocalDate()
	}
}
