package com.elmistr.backend.requests

import com.elmistr.backend.enums.App
import com.elmistr.backend.enums.DevicePlatform
import com.elmistr.backend.services.VersionNumber
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/** Empty, or an address on the web. */
private const val LINK = "\\s*(https?://\\S+)?\\s*"

data class AppVersionFilter(val app: App?, val platform: DevicePlatform?)

data class CreateAppVersionRequest(
	@field:Schema(description = "`USER` is the parent app. It cannot be changed later")
	val app: App,
	val platform: DevicePlatform,
	@field:Pattern(regexp = VersionNumber.PATTERN, message = "{validation.version}")
	@field:Schema(description = "Anything older has to update", example = "1.4.0")
	val minimumVersion: String,
	@field:Pattern(regexp = VersionNumber.PATTERN, message = "{validation.version}")
	@field:Schema(description = "Anything older is asked to update. Not older than `minimumVersion`", example = "1.10.2")
	val latestVersion: String,
	@field:Size(max = 500, message = "{validation.max}") @field:Pattern(regexp = LINK, message = "{validation.link}")
	@field:Schema(description = "Where people update, such as the page in the store")
	val storeUrl: String?,
)

/** Fields left out are not changed. */
data class UpdateAppVersionRequest(
	@field:Pattern(regexp = VersionNumber.PATTERN, message = "{validation.version}")
	val minimumVersion: String?,
	@field:Pattern(regexp = VersionNumber.PATTERN, message = "{validation.version}")
	val latestVersion: String?,
	@field:Size(max = 500, message = "{validation.max}") @field:Pattern(regexp = LINK, message = "{validation.link}")
	@field:Schema(description = "An empty text removes it")
	val storeUrl: String?,
)

data class AppSettingFilter(
	/** Part of the name, value or description. */
	@field:Size(max = 100, message = "{validation.max}")
	val search: String?,
	val enabled: Boolean?,
)

data class CreateAppSettingRequest(
	@field:Pattern(regexp = "[A-Za-z][A-Za-z0-9_.]{0,99}", message = "{validation.settingName}")
	@field:Schema(description = "What the apps look for. It cannot be changed later", example = "maintenance")
	val name: String,
	val enabled: Boolean,
	@field:Size(max = 500, message = "{validation.max}")
	@field:Schema(description = "Never a password or key")
	val value: String?,
	@field:Size(max = 300, message = "{validation.max}")
	val description: String?,
	@field:Schema(description = "Whether the apps get it. Everyone can then read it, also without signing in")
	val forApps: Boolean,
)

/** Fields left out are not changed. An empty text removes it. */
data class UpdateAppSettingRequest(
	val enabled: Boolean?,
	@field:Size(max = 500, message = "{validation.max}")
	val value: String?,
	@field:Size(max = 300, message = "{validation.max}")
	val description: String?,
	val forApps: Boolean?,
)
