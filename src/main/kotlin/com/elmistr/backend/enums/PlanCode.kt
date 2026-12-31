package com.elmistr.backend.enums

/** The plans of a teacher, from the smallest to the biggest. The limits and prices are in the database, see `Plan`. */
enum class PlanCode {
	FREE, START, PLUS, PRO, MAX;

	/** Its name for people, the same in every language. */
	val title get() = name.lowercase().replaceFirstChar(Char::uppercase)
}

/** How long a plan is given for: a month, or until the end of a season of the teacher. */
enum class PlanPeriod { MONTH, SEASON }
