package com.elmistr.backend.responses

import com.elmistr.backend.entities.AppSetting
import com.elmistr.backend.entities.AppVersion
import com.elmistr.backend.enums.App
import com.elmistr.backend.enums.AppUpdate
import com.elmistr.backend.enums.DevicePlatform
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

data class AppVersionResponse(
	val id: UUID,
	val app: App,
	val platform: DevicePlatform,
	val minimumVersion: String,
	val latestVersion: String,
	val storeUrl: String?,
	val createdAt: Instant?,
	val updatedAt: Instant?,
)

data class AppSettingResponse(
	val id: UUID,
	val name: String,
	val enabled: Boolean,
	val value: String?,
	val description: String?,
	val forApps: Boolean,
	val createdAt: Instant?,
	val updatedAt: Instant?,
)

/** What an app needs to know when it starts. */
data class AppConfigResponse(
	@field:Schema(description = "`REQUIRED`: stop here and only offer `storeUrl`. `SUGGESTED`: offer it, and go on")
	val update: AppUpdate,
	@field:Schema(description = "Null when no version was set for this app and platform")
	val latestVersion: String?,
	val storeUrl: String?,
	@field:Schema(description = "By name. One that is missing was never added or is not for the apps, so the app uses its own default")
	val settings: Map<String, AppSettingValue>,
)

data class AppSettingValue(val enabled: Boolean, val value: String?)

fun AppVersion.toResponse() = AppVersionResponse(requireId(), app, platform, minimumVersion, latestVersion, storeUrl, createdAt, updatedAt)
fun AppSetting.toResponse() = AppSettingResponse(requireId(), name, enabled, value, description, forApps, createdAt, updatedAt)
