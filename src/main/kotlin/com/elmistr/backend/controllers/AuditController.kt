package com.elmistr.backend.controllers

import com.elmistr.backend.enums.AuditedKind
import com.elmistr.backend.responses.AuditLogEntry
import com.elmistr.backend.responses.AuditResponse
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.services.AuditService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Tag(name = "Audit")
@RestController
@RequestMapping("/api/audit")
class AuditController(private val audit: AuditService) : BaseController() {

	@Operation(
		summary = "Get who added something and who last changed it",
		description = "Changing the teachers or centers of a student, or the roles, subjects, grades or centers of a user, also counts as a change.",
	)
	@GetMapping("/{kind}/{id}")
	@PreAuthorize("hasAuthority('AUDIT_READ')")
	fun get(@PathVariable kind: AuditedKind, @PathVariable id: UUID): BaseResponse<AuditResponse> = ok(audit.of(kind, id))

	@Operation(
		summary = "Get the log of a user, child, center, app version or app setting",
		description = "Every change, newest first: who made it and what it was before and after. " +
			"Works for what was deleted too. Always empty for grades, subjects and roles.",
	)
	@GetMapping("/{kind}/{id}/log")
	@PreAuthorize("hasAuthority('AUDIT_READ')")
	fun log(
		@PathVariable kind: AuditedKind,
		@PathVariable id: UUID,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<AuditLogEntry>> = ok(audit.log(kind, id, page, size))
}
