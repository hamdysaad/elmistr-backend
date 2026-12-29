package com.elmistr.backend.requests

import com.elmistr.backend.enums.Relation
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/** Fields left out are not changed. An empty [email] removes it. Only admins may send [phone]: everyone else needs a code. */
data class UpdateProfileRequest(
	@field:Size(max = 75, message = "{validation.max}") @field:Pattern(regexp = ".*\\S.*", message = "{validation.required}")
	val firstName: String?,
	@field:Size(max = 75, message = "{validation.max}") @field:Pattern(regexp = ".*\\S.*", message = "{validation.required}")
	val lastName: String?,
	@field:Email(message = "{validation.email}") @field:Size(max = 254, message = "{validation.max}")
	val email: String?,
	val phone: String?,
	val relation: Relation?,
	/** For a user who studies. An empty one removes it. */
	val grade: String?,
)
