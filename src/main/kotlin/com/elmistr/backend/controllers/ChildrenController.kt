package com.elmistr.backend.controllers

import com.elmistr.backend.requests.ChildFilter
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.ChildDetailsResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.StudyGroupResponse
import com.elmistr.backend.services.ChildService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springdoc.core.annotations.ParameterObject
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.responses.AttendanceResponse
import com.elmistr.backend.responses.MembershipsResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.GroupSessionService
import com.elmistr.backend.services.MembershipService
import com.elmistr.backend.services.TeachingGroupService
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PutMapping
import java.util.UUID

/** Users manage their children in the app. Admins only change which teachers and centers they learn with. */
@Tag(name = "Children")
@RestController
@RequestMapping("/api/children")
class ChildrenController(
	private val children: ChildService,
	private val memberships: MembershipService,
	private val groups: TeachingGroupService,
	private val sessions: GroupSessionService,
) : BaseController() {

	@Operation(summary = "List the children of all users", description = PAGING + " Sort by `name` or `createdAt`. Newest first by default.")
	@GetMapping
	@PreAuthorize("hasAuthority('CHILD_READ')")
	fun list(
		@ParameterObject @Valid @ModelAttribute filter: ChildFilter,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@RequestParam(required = false) sort: String?,
	): BaseResponse<PageResponse<ChildDetailsResponse>> = ok(children.searchForAdmin(filter, page, size, sort))

	@Operation(summary = "Get a child and the user who manages them")
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('CHILD_READ')")
	fun get(@PathVariable id: UUID): BaseResponse<ChildDetailsResponse> = ok(children.getForAdmin(id))

	@Operation(summary = "List the groups a child is in", description = "With the teacher and season of each. The latest first, also in seasons that have ended.")
	@GetMapping("/{id}/study-groups")
	@PreAuthorize("hasAuthority('CHILD_READ') and hasAuthority('MEMBERSHIP_READ')")
	fun studyGroups(@PathVariable id: UUID): BaseResponse<List<StudyGroupResponse>> = ok(groups.ofStudent(StudentKind.CHILD, id))

	@Operation(summary = "Get the attendance of a child", description = "Their sessions with all teachers, the latest first, with the totals.")
	@GetMapping("/{id}/attendance")
	@PreAuthorize("hasAuthority('CHILD_READ') and hasAuthority('MEMBERSHIP_READ')")
	fun attendance(
		@PathVariable id: UUID,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<AttendanceResponse> = ok(sessions.ofStudent(StudentKind.CHILD, id, page, size, withNotes = true))

	@Operation(summary = "List the teachers and centers a child learns with")
	@GetMapping("/{id}/memberships")
	@PreAuthorize("hasAuthority('MEMBERSHIP_READ')")
	fun memberships(@PathVariable id: UUID): BaseResponse<MembershipsResponse> = ok(memberships.ofChild(id))

	@Operation(summary = "Add a teacher to a child", description = "A child can have many. A teacher must be approved. Adding one twice changes nothing.")
	@PutMapping("/{id}/teachers/{teacherId}")
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun addTeacher(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable teacherId: UUID): BaseResponse<Void> =
		done { memberships.addTeacher(jwt.userId, StudentKind.CHILD, id, teacherId) }

	@Operation(summary = "Add a center to a child", description = "A child can have many. A center must be switched on. Adding one twice changes nothing.")
	@PutMapping("/{id}/centers/{centerId}")
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun addCenter(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable centerId: UUID): BaseResponse<Void> =
		done { memberships.addCenter(jwt.userId, StudentKind.CHILD, id, centerId) }

	@Operation(summary = "Remove a teacher from a child")
	@DeleteMapping("/{id}/teachers/{teacherId}")
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun removeTeacher(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable teacherId: UUID): BaseResponse<Void> =
		done { memberships.removeTeacher(jwt.userId, StudentKind.CHILD, id, teacherId) }

	@Operation(summary = "Remove a center from a child")
	@DeleteMapping("/{id}/centers/{centerId}")
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun removeCenter(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable centerId: UUID): BaseResponse<Void> =
		done { memberships.removeCenter(jwt.userId, StudentKind.CHILD, id, centerId) }
}
