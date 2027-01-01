package com.elmistr.backend.services

import com.elmistr.backend.enums.App
import com.elmistr.backend.enums.AppUpdate
import com.elmistr.backend.enums.DevicePlatform
import com.elmistr.backend.exceptions.InvalidFieldsException
import com.elmistr.backend.repositories.AppSettingRepository
import com.elmistr.backend.repositories.AppVersionRepository
import com.elmistr.backend.responses.AppConfigResponse
import com.elmistr.backend.responses.AppSettingValue
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** What the apps ask for when they start, before anyone signs in. */
@Service
@Transactional(readOnly = true)
class AppConfigService(private val versions: AppVersionRepository, private val settings: AppSettingRepository) : BaseService() {

	fun get(app: App, platform: DevicePlatform, version: String): AppConfigResponse {
		val used = VersionNumber.of(version) ?: throw InvalidFieldsException(mapOf("version" to "validation.version"))
		val known = versions.findByAppAndPlatform(app, platform)
		fun isOlderThan(other: String?) = other?.let(VersionNumber::of)?.let { used < it } ?: false
		val update = when {
			isOlderThan(known?.minimumVersion) -> AppUpdate.REQUIRED
			isOlderThan(known?.latestVersion) -> AppUpdate.SUGGESTED
			else -> AppUpdate.NONE
		}
		return AppConfigResponse(update, known?.latestVersion, known?.storeUrl, settings.findByForAppsTrueOrderByName().associate { it.name to AppSettingValue(it.enabled, it.value) })
	}
}
