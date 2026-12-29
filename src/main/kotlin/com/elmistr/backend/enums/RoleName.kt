package com.elmistr.backend.enums

enum class RoleName {
	SUPER_ADMIN, ADMIN,

	/** Signs in for one center. Only given together with that center, never on its own. */
	CENTER,
	TEACHER, USER;

	/** Only a super admin may grant these roles or manage the people who hold them. */
	val isPrivileged get() = this == SUPER_ADMIN || this == ADMIN
}
