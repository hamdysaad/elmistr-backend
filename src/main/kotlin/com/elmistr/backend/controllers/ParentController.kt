package com.elmistr.backend.controllers

import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.ParentResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.ParentService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** Parents are the users who have children. */
@Tag(name = "Parents")
@RestController
@RequestMapping("/api")
class ParentController(private val parents: ParentService) : BaseController() {

	@Operation(
		summary = "List the parents with their children",
		description = "`search` matches part of the name, email or phone number of the parent, or the name of a child. " + PAGING + " Sort by `name` or `createdAt`. Newest first by default.",
	)
	@GetMapping("/parents")
	@PreAuthorize("hasAuthority('CHILD_READ')")
	fun list(
		@RequestParam(required = false) search: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@RequestParam(required = false) sort: String?,
	): BaseResponse<PageResponse<ParentResponse>> = ok(parents.search(null, search, page, size, sort))

	@Operation(summary = "List the parents of a teacher's students", description = "With only the children who learn with this teacher. Search and sort as in `GET /api/parents`.")
	@GetMapping("/users/{id}/parents")
	@PreAuthorize("hasAuthority('CHILD_READ') and hasAuthority('MEMBERSHIP_READ')")
	fun ofTeacher(
		@PathVariable id: UUID,
		@RequestParam(required = false) search: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@RequestParam(required = false) sort: String?,
	): BaseResponse<PageResponse<ParentResponse>> = ok(parents.search(id, search, page, size, sort))

	@Operation(
		summary = "List the parents of my students",
		description = "For teachers and center accounts, with only the children who learn there. The newest first. Teachers also get the phone number of the parent, and nobody gets the email. " +
			"A teacher who added a child with a phone number sees the parent once the parent has filled in the child. `search` matches part of what is shown.",
	)
	@GetMapping("/me/parents")
	@PreAuthorize("hasAuthority('MY_STUDENTS_READ')")
	fun own(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) search: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<ParentResponse>> = ok(parents.ofOwnStudents(jwt.userId, search, page, size))
}
