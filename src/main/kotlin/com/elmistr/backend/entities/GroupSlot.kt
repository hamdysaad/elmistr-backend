package com.elmistr.backend.entities

import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.SQLRestriction
import org.hibernate.type.SqlTypes
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** A time in a [season] when a teacher can teach. It is free until it is in [TeachingGroup.slots], and is then when that group meets. */
@Entity
@Table(name = "group_slots")
@SQLRestriction(NOT_DELETED)
class GroupSlot(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "season_id", nullable = false, updatable = false)
	var season: Season,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var weekday: DayOfWeek,
	/** Null when it repeats every week. */
	var onlyOn: LocalDate?,
	/** After midnight, in Egypt. */
	@Column(nullable = false)
	var startMinute: Int,
	@Column(nullable = false)
	var minutes: Int,
) : BaseEntity() {
	/** Only for queries: it changes when the slots of a group are saved. */
	@Column(name = "group_id", insertable = false, updatable = false)
	var groupId: UUID? = null
		protected set

	/** Null while it is not deleted. */
	var deletedAt: Instant? = null

	fun isOn(date: LocalDate) = if (onlyOn == null) weekday == date.dayOfWeek else onlyOn == date

	/** Whether it comes after today. */
	fun isAhead() = onlyOn?.let { it > Season.today() } != false

	fun sameTimeAs(other: GroupSlot) =
		weekday == other.weekday && onlyOn == other.onlyOn && startMinute == other.startMinute && minutes == other.minutes

	fun overlaps(other: GroupSlot) = weekday == other.weekday &&
		(onlyOn == null || other.onlyOn == null || onlyOn == other.onlyOn) &&
		startMinute < other.startMinute + other.minutes && other.startMinute < startMinute + minutes
}
