package com.elmistr.backend.responses

import java.time.Instant

/** [name] is what the app sent as `deviceName` when signing in. */
data class DeviceResponse(
	val id: String,
	val name: String?,
	val signedInAt: Instant?,
	val lastUsedAt: Instant,
	val current: Boolean,
)
