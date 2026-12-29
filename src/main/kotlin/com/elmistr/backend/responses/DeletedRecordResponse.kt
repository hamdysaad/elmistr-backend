package com.elmistr.backend.responses

import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class DeletedRecordResponse(
	val id: UUID,
	@field:Schema(description = "Null for a session. Grades and subjects are in the language of the caller")
	val name: String?,
	@field:Schema(description = "The user who manages the child, or the teacher of the session or group. Null for the others")
	val owner: AuditPerson?,
	@field:Schema(description = "The dates of the session, also for a group. Null for the others")
	val startDate: LocalDate?,
	val endDate: LocalDate?,
	val deletedAt: Instant,
	val deletedBy: AuditPerson?,
)
