package com.elmistr.backend.enums

enum class OnlinePaymentStatus {
	/** The page to pay on is open. */
	PENDING,
	PAID,
	FAILED,

	/** Never stored: it was not paid in time. */
	EXPIRED,
}
