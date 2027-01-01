package com.elmistr.backend.entities

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

/** A switch with an optional text, which admins change without a new version of anything. Never for a password or key. */
@Entity
@Table(name = "app_settings")
class AppSetting(
	/** The apps look for it by this, so it never changes. */
	@Column(nullable = false, updatable = false)
	var name: String,
	@Column(nullable = false)
	var enabled: Boolean,
	@Column(name = "setting_value")
	var value: String?,
	/** What it does, for admins. */
	var description: String?,
	/** Whether the apps get it. Everyone can then read it. */
	@Column(nullable = false)
	var forApps: Boolean,
) : AuditedEntity()
