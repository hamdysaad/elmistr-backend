package com.elmistr.backend.entities

import com.elmistr.backend.enums.App
import com.elmistr.backend.enums.DevicePlatform
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

/** Which versions of an [app] still work on a [platform]. */
@Entity
@Table(name = "app_versions")
class AppVersion(
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var app: App,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var platform: DevicePlatform,
	/** Anything older has to update. */
	@Column(nullable = false)
	var minimumVersion: String,
	/** Anything older is asked to update. Never older than [minimumVersion]. */
	@Column(nullable = false)
	var latestVersion: String,
	var storeUrl: String?,
) : AuditedEntity()
