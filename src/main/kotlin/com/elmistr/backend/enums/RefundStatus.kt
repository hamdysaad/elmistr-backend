package com.elmistr.backend.enums

enum class RefundStatus {
	TO_REFUND,
	REFUNDED,

	/** The teacher marked it, but the parent says that it did not arrive. */
	NOT_RECEIVED,
}
