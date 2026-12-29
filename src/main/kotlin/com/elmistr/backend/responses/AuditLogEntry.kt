package com.elmistr.backend.responses

import com.elmistr.backend.enums.AuditAction
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant

data class AuditLogEntry(
	val id: Long,
	val action: AuditAction,
	val at: Instant,
	@field:Schema(description = "Null if nobody was signed in, such as someone who registered or reset their password")
	val by: AuditPerson?,
	@field:Schema(description = "Empty when the record was created or deleted")
	val changes: List<AuditChange>,
)

/** Also how a change is stored, so renaming anything here needs a migration. */
data class AuditChange(
	@field:Schema(description = "What changed, such as `status`, `teachers` or `prices`. For `password` no values are given.")
	val field: String,
	@field:Schema(description = "The value before, for fields with one value")
	val from: String? = null,
	val to: String? = null,
	@field:Schema(description = "For lists: names or codes, as they were at the time")
	val added: List<String> = emptyList(),
	val removed: List<String> = emptyList(),
)
