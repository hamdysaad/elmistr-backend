package com.elmistr.backend.enums

/** Whether a teacher can get online money. */
enum class PayoutStatus {
	/** An admin has to register it with the payment company. */
	CHECKING,
	CHECKED,
	REJECTED,
}
