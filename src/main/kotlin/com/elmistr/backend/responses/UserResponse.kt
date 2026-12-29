package com.elmistr.backend.responses

import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.Permission
import com.elmistr.backend.enums.Relation
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.enums.UserStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

data class UserResponse(
	val id: UUID,
	val firstName: String,
	val lastName: String,
	val fullName: String,
	val email: String?,
	val emailVerified: Boolean,
	val phone: String?,
	val phoneVerified: Boolean,
	val hasPassword: Boolean,
	@field:Schema(description = "True while the account exists only because a teacher added a student with this phone number. It has no name until its owner signs up")
	val invited: Boolean,
	val status: UserStatus,
	val roles: Set<RoleName>,
	val permissions: Set<Permission>,
	@field:Schema(description = "Only for users with children")
	val relation: Relation?,
	@field:Schema(description = "The code of the grade a user studies in. Null if they do not study")
	val grade: String?,
	@field:Schema(description = "Only for teachers")
	val subjects: Set<String>,
	@field:Schema(description = "Only for teachers")
	val teachingPlaces: Set<TeachingPlace>,
	@field:Schema(description = "Only for center accounts: the center they sign in for")
	val managedCenterId: UUID?,
	@field:Schema(description = "When a teacher sent their photo and ID to be checked. A pending teacher without it is not ready for review")
	val reviewRequestedAt: Instant?,
	@field:Schema(description = "What a teacher must fix before sending their photo and ID again. Null unless an admin turned them down")
	val rejectionReason: String?,
	val passwordChangedAt: Instant?,
	val createdAt: Instant?,
)

fun User.toResponse() = UserResponse(
	id = requireId(),
	firstName = firstName,
	lastName = lastName,
	fullName = fullName,
	email = email,
	emailVerified = emailVerified,
	phone = phone,
	phoneVerified = phoneVerified,
	hasPassword = passwordHash != null,
	invited = invitedAt != null,
	status = status,
	roles = roleNames(),
	permissions = effectivePermissions(),
	relation = relation,
	grade = grade,
	subjects = subjects.toSortedSet(),
	teachingPlaces = teachingPlaces.mapTo(sortedSetOf()) { it.place },
	managedCenterId = managedCenterId,
	reviewRequestedAt = reviewRequestedAt,
	rejectionReason = rejectionReason,
	passwordChangedAt = passwordChangedAt,
	createdAt = createdAt,
)
