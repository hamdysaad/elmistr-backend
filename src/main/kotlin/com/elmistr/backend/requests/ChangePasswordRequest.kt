package com.elmistr.backend.requests

import com.elmistr.backend.common.ValidPassword

data class ChangePasswordRequest(
	/** Not needed when the account has no password yet. */
	val currentPassword: String?,
	@field:ValidPassword
	val newPassword: String,
	/** This device always stays signed in. */
	val logOutOtherDevices: Boolean = true,
)
