package com.elmistr.backend.enums

/** Checked with `@PreAuthorize("hasAuthority('...')")`. Which roles hold which is in `role_permissions`. */
enum class Permission {
	USER_READ, USER_CREATE, USER_UPDATE, USER_STATUS_UPDATE, USER_ROLE_ASSIGN, ROLE_READ, ROLE_UPDATE
}
