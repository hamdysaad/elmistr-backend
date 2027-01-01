package com.elmistr.backend.enums

/** What an app has to tell someone who uses it. */
enum class AppUpdate {
	NONE,

	/** There is a newer version, but this one still works. */
	SUGGESTED,

	/** This version does not work any more. */
	REQUIRED,
}
