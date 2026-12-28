package com.elmistr.backend.enums

enum class RoleName {
	SUPER_ADMIN, ADMIN, TEACHER, PARENT, STUDENT;

	/** Only a super admin may grant these roles or manage the people who hold them. */
	val isPrivileged get() = this == SUPER_ADMIN || this == ADMIN
}
