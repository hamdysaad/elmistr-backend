package com.elmistr.backend.services

import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.Season
import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.responses.PlannedPayment
import java.time.LocalDate

/** Which lessons a booking has, and when they are paid: a term and a year every four weeks, and anything shorter at once. */
class LessonSchedule(slots: Collection<GroupSlot>, private val season: Season, private val length: BookingLength, count: Int?, from: LocalDate) {
	private val all = lessons(slots, season, maxOf(from, season.startDate), season.endDate)
	val lessons: List<LocalDate> = length.weeks?.let { weeks -> all.takeWhile { it < all.first().plusWeeks(weeks) } }
		?: all.take(if (length == BookingLength.ONE_SESSION) 1 else count ?: 0)

	/** Longer ones get shorter when the season ends, but a number of sessions must fit. */
	val fits: Boolean = lessons.isNotEmpty() && (length != BookingLength.SEVERAL_SESSIONS || lessons.size == count)

	fun payments(price: Int): List<PlannedPayment> {
		val first = lessons.first()
		val parts = if (length.weeks == null) listOf(first to lessons) else partsOf(first, lessons)
		return parts.mapIndexed { index, (start, part) ->
			// The first is brought to the first lesson, and the others the day before their four weeks start.
			PlannedPayment(index + 1, part.size, part.size * price, part.first(), part.last(), if (index == 0) first else start.minusDays(1))
		}
	}

	companion object {
		const val WEEKS_PAID = 4L

		/** Each with the day on which its four weeks start. */
		fun partsOf(first: LocalDate, lessons: List<LocalDate>): List<Pair<LocalDate, List<LocalDate>>> =
			generateSequence(first) { it.plusWeeks(WEEKS_PAID) }.takeWhile { it <= lessons.last() }
				.map { start -> start to lessons.filter { it >= start && it < start.plusWeeks(WEEKS_PAID) } }.filter { it.second.isNotEmpty() }.toList()

		/** A day is there twice when the group meets twice on it. */
		fun lessons(slots: Collection<GroupSlot>, season: Season, from: LocalDate, to: LocalDate): List<LocalDate> {
			val end = minOf(to, season.endDate)
			if (from > end) return emptyList()
			return from.datesUntil(end.plusDays(1)).toList().flatMap { day -> slots.filter { it.isOn(day) }.map { day } }
		}
	}
}
