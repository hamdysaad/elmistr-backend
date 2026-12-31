package com.elmistr.backend.enums

/** What a store says about a purchase. */
enum class StorePurchaseStatus {
	/** The store waits for the money, for example of a code that is paid in a shop. */
	WAITING,
	/** For a month: until it expires. */
	PAID,
	/** A month that was not renewed. It can be paid again later. */
	ENDED,
	REFUNDED,
	/** The money never came. */
	FAILED,
}
