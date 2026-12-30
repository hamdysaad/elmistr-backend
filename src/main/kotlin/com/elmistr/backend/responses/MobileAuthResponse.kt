package com.elmistr.backend.responses

import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.Relation
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.enums.UserStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

data class MobileAuthResponse(val user: MobileUserResponse, val tokens: TokenResponse)

/** What the teacher and parent apps need of [UserResponse], under the same names. */
data class MobileUserResponse(
	val id: UUID,
	val firstName: String,
	val lastName: String,
	val fullName: String,
	val email: String?,
	val phone: String?,
	val hasPassword: Boolean,
	val status: UserStatus,
	val roles: Set<RoleName>,
	@field:Schema(description = "Only for users with children")
	val relation: Relation?,
	@field:Schema(description = "The code of the grade a user studies in. Null if they do not study")
	val grade: String?,
	@field:Schema(description = "Only for teachers")
	val subjects: Set<String>,
	@field:Schema(description = "Only for teachers")
	val teachingPlaces: Set<TeachingPlace>,
	@field:Schema(description = "When a teacher sent their photo and ID to be checked. A pending teacher without it is not ready for review")
	val reviewRequestedAt: Instant?,
	@field:Schema(description = "What a teacher must fix before sending their photo and ID again. Null unless an admin turned them down")
	val rejectionReason: String?,
)

fun User.toMobileResponse() = MobileUserResponse(
	id = requireId(),
	firstName = firstName,
	lastName = lastName,
	fullName = fullName,
	email = email,
	phone = phone,
	hasPassword = passwordHash != null,
	status = status,
	roles = roleNames(),
	relation = relation,
	grade = grade,
	subjects = subjects.toSortedSet(),
	teachingPlaces = teachingPlaces.mapTo(sortedSetOf()) { it.place },
	reviewRequestedAt = reviewRequestedAt,
	rejectionReason = rejectionReason,
)
