package com.elmistr.backend.responses

import com.elmistr.backend.entities.Child
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.Relation
import com.elmistr.backend.enums.UserStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

/** A user with children. */
data class ParentResponse(
	val id: UUID,
	@field:Schema(description = "Null until the parent signs up. For a teacher who added the child with the phone number of the parent, null until the parent has filled in the child")
	val fullName: String?,
	val relation: Relation?,
	@field:Schema(description = "For admins, and for a teacher who can see the parent")
	val phone: String?,
	@field:Schema(description = "Only for admins")
	val email: String?,
	@field:Schema(description = "Only for admins")
	val status: UserStatus?,
	@field:Schema(description = "Only for admins: a teacher added their child, and they have not signed up yet")
	val invited: Boolean?,
	@field:Schema(description = "In order of name. Of a teacher or center, only those who learn there")
	val children: List<ParentChildResponse>,
)

data class ParentChildResponse(val id: UUID, val fullName: String, val grade: String)

fun Child.toParentChild() = ParentChildResponse(requireId(), fullName, grade)

fun User.toParent(children: List<Child>) =
	ParentResponse(requireId(), fullName.ifEmpty { null }, relation, phone, email, status, invitedAt != null, children.map { it.toParentChild() })

/** As a teacher or center sees them. A teacher can call the parents of their students. */
fun User.toOwnParent(children: List<Child>, known: Boolean, withPhone: Boolean) = ParentResponse(
	requireId(), if (known) fullName.ifEmpty { null } else null, if (known) relation else null,
	phone = if (known && withPhone) phone else null, email = null, status = null, invited = null, children.map { it.toParentChild() },
)
