package com.elmistr.backend.enums

enum class BookingStatus {
	/** The teacher has to answer. */
	WAITING,

	/** The teacher offered another group, and the parent has to answer. */
	OFFERED,

	/** The student is in the group, but nothing is paid yet. */
	ACCEPTED,

	/** The first payment has arrived. */
	CONFIRMED,

	/** Every session that was paid has been held. */
	FINISHED,

	/** The student left the group before that. */
	ENDED,
	DECLINED,

	/** By the parent. */
	CANCELLED,
	NOT_ANSWERED,

	/** The teacher gave the place away because nothing was paid. */
	NOT_PAID;

	val isOpen get() = this <= CONFIRMED

	/** The student is in the group with it. */
	val isRunning get() = this == ACCEPTED || this == CONFIRMED
}
