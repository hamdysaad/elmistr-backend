package com.elmistr.backend.controllers

import com.elmistr.backend.enums.Permission
import com.elmistr.backend.requests.ChildFilter
import com.elmistr.backend.requests.CreateChildRequest
import com.elmistr.backend.requests.UpdateChildRequest
import com.elmistr.backend.responses.AttendanceResponse
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.ChildResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.ChildService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import com.elmistr.backend.responses.MembershipsResponse
import com.elmistr.backend.responses.StudyGroupResponse
import com.elmistr.backend.services.GroupSessionService
import com.elmistr.backend.services.MembershipService
import com.elmistr.backend.services.TeachingGroupService
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import java.util.UUID

/** A user's own children. */
@Tag(name = "My children", description = "Sort by `name` or `createdAt` (the default).")
@RestController
@RequestMapping("/api/me/children")
class MyChildrenController(
	private val children: ChildService,
	private val memberships: MembershipService,
	private val groups: TeachingGroupService,
	private val sessions: GroupSessionService,
) :
	CrudController<ChildFilter, CreateChildRequest, UpdateChildRequest, ChildResponse>(children) {
	override val access = CrudAccess(Permission.MY_CHILDREN_READ, Permission.MY_CHILDREN_CREATE, Permission.MY_CHILDREN_UPDATE, Permission.MY_CHILDREN_DELETE)

	@Operation(summary = "Remove a child")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_CHILDREN_DELETE')")
	fun remove(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<Void> = done { children.remove(jwt.userId, id) }

	@Operation(summary = "List the teachers and centers my child learns with")
	@GetMapping("/{id}/memberships")
	@PreAuthorize("hasAuthority('MY_MEMBERSHIPS_READ')")
	fun memberships(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<MembershipsResponse> = ok(memberships.ofOwnChild(jwt.userId, id))

	@Operation(summary = "List the groups my child is in", description = "With the teacher, season, lesson times and price of each. The latest first, also in seasons that have ended.")
	@GetMapping("/{id}/study-groups")
	@PreAuthorize("hasAuthority('MY_MEMBERSHIPS_READ')")
	fun studyGroups(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<List<StudyGroupResponse>> = ok(groups.ofOwnChild(jwt.userId, id))

	@Operation(summary = "Get the attendance of my child", description = "The sessions with all teachers, the latest first, with the totals. With `teacherId`, only those with that teacher. The marks, behavior and report of a session show once the teacher has sent its report.")
	@GetMapping("/{id}/attendance")
	@PreAuthorize("hasAuthority('MY_MEMBERSHIPS_READ')")
	fun attendance(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@RequestParam(required = false) teacherId: UUID?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<AttendanceResponse> = ok(sessions.ofOwnChild(jwt.userId, id, teacherId, page, size))
}
