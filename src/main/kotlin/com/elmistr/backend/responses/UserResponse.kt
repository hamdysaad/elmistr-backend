package com.elmistr.backend.responses

import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.Permission
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.UserStatus
import java.time.Instant

data class UserResponse(
	val id: Long,
	val fullName: String,
	val email: String?,
	val emailVerified: Boolean,
	val phone: String?,
	val phoneVerified: Boolean,
	val hasPassword: Boolean,
	val status: UserStatus,
	val roles: Set<RoleName>,
	val permissions: Set<Permission>,
	val createdAt: Instant?,
)

fun User.toResponse() = UserResponse(
	id = requireId(),
	fullName = fullName,
	email = email,
	emailVerified = emailVerified,
	phone = phone,
	phoneVerified = phoneVerified,
	hasPassword = passwordHash != null,
	status = status,
	roles = roleNames(),
	permissions = effectivePermissions(),
	createdAt = createdAt,
)
