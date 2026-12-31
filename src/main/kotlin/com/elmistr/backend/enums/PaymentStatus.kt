package com.elmistr.backend.enums

enum class PaymentStatus {
	/** Also when its day has not come yet. */
	DUE,

	/** Never stored: it is due, and its day has passed. */
	LATE,
	PAID,

	/** The student missed as many sessions before as it is for. */
	NO_CHARGE,
	CANCELLED,
}
