package com.elmistr.backend.enums

/** How many sessions someone pays for at once. A teacher has a price for each. */
enum class BookingLength(
	/** The most that it can be. Null when it is counted in [weeks]. */
	val sessions: Int?,
	val weeks: Long?,
) {
	ONE_SESSION(1, null),
	SEVERAL_SESSIONS(15, null),
	TERM(null, 16),
	FULL_YEAR(null, 32),
}
