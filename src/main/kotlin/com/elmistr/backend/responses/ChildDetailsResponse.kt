package com.elmistr.backend.responses

import com.elmistr.backend.entities.Child
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.Relation
import com.elmistr.backend.enums.SchoolType
import com.elmistr.backend.enums.UserStatus
import java.time.Instant
import java.util.UUID

/** A child as admins see it, with the user who manages it. */
data class ChildDetailsResponse(
	val id: UUID,
	val firstName: String,
	val lastName: String,
	val grade: String,
	val schoolType: SchoolType?,
	val school: String?,
	val createdAt: Instant?,
	val updatedAt: Instant?,
	val user: ChildUserResponse,
)

data class ChildUserResponse(
	val id: UUID,
	val fullName: String,
	val email: String?,
	val phone: String?,
	val relation: Relation?,
	val status: UserStatus,
	/** Added by a teacher and not signed up yet. */
	val invited: Boolean,
)

fun Child.toDetails(user: User) = ChildDetailsResponse(
	requireId(), firstName, lastName, grade, schoolType, school, createdAt, updatedAt,
	ChildUserResponse(user.requireId(), user.fullName, user.email, user.phone, user.relation, user.status, user.invitedAt != null),
)
