package com.elmistr.backend.entities

/** Someone who learns with teachers and at centers, as many as they like: a [User] or a [Child]. */
interface Student {
	val teachers: MutableSet<User>
	val studyCenters: MutableSet<Center>

	/** See [AuditedEntity.touch]. */
	fun touch()
}
