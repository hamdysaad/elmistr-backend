package com.elmistr.backend.responses

import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

data class AuditResponse(
	val createdAt: Instant?,
	@field:Schema(description = "Null if nobody was signed in, such as someone who registered, or if it is from before this was recorded")
	val createdBy: AuditPerson?,
	val updatedAt: Instant?,
	@field:Schema(description = "Null for the same reasons as `createdBy`")
	val updatedBy: AuditPerson?,
)

data class AuditPerson(val id: UUID, val fullName: String)
