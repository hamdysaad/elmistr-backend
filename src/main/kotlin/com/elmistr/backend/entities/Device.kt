package com.elmistr.backend.entities

import com.elmistr.backend.enums.DevicePlatform
import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated

/** What an app said about the phone when signing in. Only the login of the apps sends more than a name. */
@Embeddable
class Device(
	@Column(name = "device_name")
	var name: String?,
	@Enumerated(EnumType.STRING)
	@Column(name = "device_platform")
	var platform: DevicePlatform? = null,
	@Column(name = "device_os_version")
	var osVersion: String? = null,
	@Column(name = "device_app_version")
	var appVersion: String? = null,
)
