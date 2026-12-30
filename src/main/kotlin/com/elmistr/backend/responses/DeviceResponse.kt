package com.elmistr.backend.responses

import com.elmistr.backend.enums.DevicePlatform
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant

/** [name] is what the app sent about the device when signing in. */
data class DeviceResponse(
	val id: String,
	val name: String?,
	@field:Schema(description = "Null unless the sign-in was at `POST /api/auth/login/mobile`")
	val platform: DevicePlatform?,
	val osVersion: String?,
	val appVersion: String?,
	val signedInAt: Instant?,
	val lastUsedAt: Instant,
	val current: Boolean,
)
