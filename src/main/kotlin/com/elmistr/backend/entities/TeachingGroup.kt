package com.elmistr.backend.entities

import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.TeachingPlace
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.SQLRestriction
import org.hibernate.type.SqlTypes
import java.time.LocalDate

/** Students who learn together, or a single one. The price is the teacher's for this grade and place. */
@Entity
@Table(name = "teaching_groups")
@SQLRestriction(NOT_DELETED)
class TeachingGroup(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "season_id", nullable = false, updatable = false)
	var season: Season,
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "teacher_id", nullable = false, updatable = false)
	var teacher: User,
	@Column(nullable = false)
	var name: String,
	/** The code of a [Grade]. */
	@Column(nullable = false)
	var grade: String,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var place: TeachingPlace,
	/** Only for [TeachingPlace.CENTER]. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "center_id")
	var center: Center?,
	@Column(nullable = false)
	var seats: Int,
) : KeptEntity() {
	/** Stays open when the teacher has more students than their plan allows. Otherwise it means nothing. */
	@Column(nullable = false)
	var kept: Boolean = true

	/** One that is taken out is free again. */
	@OneToMany(cascade = [CascadeType.PERSIST, CascadeType.MERGE])
	@JoinColumn(name = "group_id")
	var slots: MutableSet<GroupSlot> = mutableSetOf()

	@OneToMany(mappedBy = "teachingGroup", cascade = [CascadeType.ALL], orphanRemoval = true)
	@OrderBy("id")
	var students: MutableList<GroupStudent> = mutableListOf()

	/** The last day for which any student has paid. */
	val paidUntil: LocalDate? get() = students.mapNotNull { it.paidUntil }.maxOrNull()

	/** The last day that someone who pays on [day] has paid for. Null when there are no lessons left. */
	fun lastDayPaid(length: BookingLength, day: LocalDate): LocalDate? {
		val first = maxOf(day, season.startDate)
		if (first > season.endDate) return null
		length.weeks?.let { return minOf(first.plusWeeks(it).minusDays(1), season.endDate) }
		return first.datesUntil(season.endDate.plusDays(1)).toList()
			.flatMap { date -> slots.filter { it.isOn(date) }.map { date } }.take(checkNotNull(length.sessions)).lastOrNull()
	}
}
