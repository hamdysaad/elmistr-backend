package com.elmistr.backend.controllers

import com.elmistr.backend.requests.CreateGroupRequest
import com.elmistr.backend.requests.CreateSessionRequest
import com.elmistr.backend.requests.UpdateSessionRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.GroupResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SessionDetailsResponse
import com.elmistr.backend.responses.SessionResponse
import com.elmistr.backend.responses.SessionStudentResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.TeachingGroupService
import com.elmistr.backend.services.TeachingSessionService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Tag(
	name = "Teaching sessions",
	description = "A teacher's own sessions, such as a school year. A session is `SAVED` after its last day, and can then only be read. " +
		"Works while the account is under review.",
)
@RestController
@RequestMapping("/api/me/teacher/sessions")
class TeachingSessionController(private val sessions: TeachingSessionService, private val groups: TeachingGroupService) : BaseController() {

	@Operation(summary = "List my sessions", description = "The latest first.")
	@GetMapping
	@PreAuthorize("hasAuthority('MY_SESSIONS_READ')")
	fun list(@AuthenticationPrincipal jwt: Jwt): BaseResponse<List<SessionResponse>> = ok(sessions.list(jwt.userId))

	@Operation(summary = "Get a session with its groups")
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_SESSIONS_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<SessionDetailsResponse> = ok(sessions.get(jwt.userId, id))

	@Operation(summary = "Create a session", description = "Its dates cannot overlap another session.")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun create(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: CreateSessionRequest): BaseResponse<SessionResponse> =
		ok(sessions.create(jwt.userId, request))

	@Operation(summary = "Change the dates of a session", description = "Fields left out are not changed.")
	@PatchMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun update(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: UpdateSessionRequest): BaseResponse<SessionResponse> =
		ok(sessions.update(jwt.userId, id, request))

	@Operation(summary = "Delete a session without groups")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun delete(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<Void> = done { sessions.delete(jwt.userId, id) }

	@Operation(
		summary = "List my students with their group in a session",
		description = "To choose who goes in a group, send its `grade`: students who have not said what they study are included. " +
			"`inGroup` is true for only those in a group, and false for only those in none. `search` matches part of the name. In order of name.",
	)
	@GetMapping("/{id}/students")
	@PreAuthorize("hasAuthority('MY_SESSIONS_READ') and hasAuthority('MY_STUDENTS_READ')")
	fun students(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) grade: String?,
		@RequestParam(required = false) inGroup: Boolean?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<SessionStudentResponse>> = ok(sessions.students(jwt.userId, id, search, grade, inGroup, page, size))

	@Operation(
		summary = "Add a group to a session",
		description = "Its grade and place must be in the teacher's profile. Two groups cannot meet at the same time. " +
			"`SLOT_TAKEN` names the group that already does.",
	)
	@PostMapping("/{id}/groups")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun addGroup(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: CreateGroupRequest): BaseResponse<GroupResponse> =
		ok(groups.create(jwt.userId, id, request))
}
