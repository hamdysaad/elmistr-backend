package com.elmistr.backend.requests

import com.elmistr.backend.enums.DevicePlatform
import com.elmistr.backend.enums.RoleName
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class MobileLoginRequest(
	/** Email or phone number. */
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 254, message = "{validation.max}")
	val identifier: String,
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 200, message = "{validation.max}")
	val password: String,
	/** Which app it is: `TEACHER` for the teacher app, `USER` for the parent app. */
	val role: App,
	@field:Valid
	val device: DeviceRequest,
) {
	enum class App(val roleName: RoleName) { TEACHER(RoleName.TEACHER), USER(RoleName.USER) }
}

/** Shown to the owner of the account in the list of signed-in devices. */
data class DeviceRequest(
	/** Such as "Samsung A54". */
	@field:NotBlank(message = "{validation.required}") @field:Size(max = 100, message = "{validation.max}")
	val name: String,
	val platform: DevicePlatform,
	/** Such as "18.2". */
	@field:Size(max = 50, message = "{validation.max}")
	val osVersion: String? = null,
	/** Such as "1.4.0". */
	@field:Size(max = 50, message = "{validation.max}")
	val appVersion: String? = null,
)
