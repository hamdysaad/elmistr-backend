package com.elmistr.backend.controllers

import com.elmistr.backend.enums.DeletedKind
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.DeletedRecordResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.services.DeletedRecordService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.Locale
import java.util.UUID

@Tag(name = "Deleted records")
@RestController
@RequestMapping("/api/deleted")
class DeletedRecordController(private val records: DeletedRecordService) : BaseController() {

	@Operation(summary = "List what was deleted", description = "Last deleted first. `search` looks in the name, the code and the name of the owner.")
	@GetMapping("/{kind}")
	@PreAuthorize("hasAuthority('RECORD_RESTORE')")
	fun list(
		@PathVariable kind: DeletedKind,
		@RequestParam(required = false) search: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@Parameter(hidden = true) locale: Locale,
	): BaseResponse<PageResponse<DeletedRecordResponse>> = ok(records.list(kind, search, page, size, locale.language))

	@Operation(
		summary = "Restore a deleted record",
		description = "A child gets back their teachers and centers, but not their groups. A session comes back without its groups, which are restored one by one after it. " +
			"The accounts of a center stay suspended. Refused while the session, center or grade it belongs to is deleted, or if its dates or time are taken.",
	)
	@PostMapping("/{kind}/{id}/restore")
	@PreAuthorize("hasAuthority('RECORD_RESTORE')")
	fun restore(@PathVariable kind: DeletedKind, @PathVariable id: UUID): BaseResponse<Void> = done { records.restore(kind, id) }
}
