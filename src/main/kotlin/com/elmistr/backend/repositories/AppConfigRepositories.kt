package com.elmistr.backend.repositories

import com.elmistr.backend.entities.AppSetting
import com.elmistr.backend.entities.AppVersion
import com.elmistr.backend.enums.App
import com.elmistr.backend.enums.DevicePlatform

interface AppVersionRepository : BaseRepository<AppVersion> {
	fun findByAppAndPlatform(app: App, platform: DevicePlatform): AppVersion?
}

interface AppSettingRepository : BaseRepository<AppSetting> {
	fun existsByName(name: String): Boolean
	fun findByForAppsTrueOrderByName(): List<AppSetting>
}
