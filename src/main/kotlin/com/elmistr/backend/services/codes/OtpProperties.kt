package com.elmistr.backend.services.codes

import org.springframework.boot.context.properties.ConfigurationProperties

/** For the one-time codes of every channel. */
@ConfigurationProperties("app.otp")
data class OtpProperties(
	/** Development only: every code is this one, and nothing is sent. Empty makes a new code each time. */
	val fixedCode: String = "",
) {
	init {
		require(fixedCode.isEmpty() || fixedCode.matches(Regex("[0-9]{6}"))) { "OTP_FIXED_CODE must be six digits" }
	}

	val isFixed: Boolean get() = fixedCode.isNotEmpty()
}
