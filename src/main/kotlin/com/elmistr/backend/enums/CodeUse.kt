package com.elmistr.backend.enums

/** What an app needs a one-time code for. A code that has to prove a phone number cannot go by email. */
enum class CodeUse(val emailToo: Boolean) {
	SIGN_UP(false),
	LOGIN(true),
	CHANGE_PHONE(false),
	RESET_PASSWORD(true),
}
