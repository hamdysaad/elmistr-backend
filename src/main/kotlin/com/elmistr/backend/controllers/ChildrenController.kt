package com.elmistr.backend.controllers

import com.elmistr.backend.requests.ChildFilter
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
import com.elmistr.backend.responses.MembershipsResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.MembershipService
import com.elmistr.backend.services.TeachingGroupService
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.ResponseStatus

/** Users manage their children in the app. Admins only change which teachers and centers they learn with. */
@Tag(name = "Children")
@RestController
@RequestMapping("/api/children")
class ChildrenController(private val children: ChildService, private val memberships: MembershipService, private val groups: TeachingGroupService) : BaseController() {

	@Operation(summary = "List the children of all users", description = PAGING + " Sort by `name` or `createdAt`. Newest first by default.")
	@GetMapping
	@PreAuthorize("hasAuthority('CHILD_READ')")
	fun list(
		@ParameterObject @Valid @ModelAttribute filter: ChildFilter,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@RequestParam(required = false) sort: String?,
	): PageResponse<ChildDetailsResponse> = children.searchForAdmin(filter, page, size, sort)

	@Operation(summary = "Get a child and the user who manages them")
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('CHILD_READ')")
	fun get(@PathVariable id: Long): ChildDetailsResponse = children.getForAdmin(id)

	@Operation(summary = "List the groups a child is in", description = "With the teacher and session of each. The latest first, also in sessions that have ended.")
	@GetMapping("/{id}/study-groups")
	@PreAuthorize("hasAuthority('CHILD_READ') and hasAuthority('MEMBERSHIP_READ')")
	fun studyGroups(@PathVariable id: Long): List<StudyGroupResponse> = groups.ofStudent(StudentKind.CHILD, id)

	@Operation(summary = "List the teachers and centers a child learns with")
	@GetMapping("/{id}/memberships")
	@PreAuthorize("hasAuthority('MEMBERSHIP_READ')")
	fun memberships(@PathVariable id: Long): MembershipsResponse = memberships.ofChild(id)

	@Operation(summary = "Add a teacher to a child", description = "A child can have many. A teacher must be approved. Adding one twice changes nothing.")
	@PutMapping("/{id}/teachers/{teacherId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun addTeacher(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long, @PathVariable teacherId: Long) =
		memberships.addTeacher(jwt.userId, StudentKind.CHILD, id, teacherId)

	@Operation(summary = "Add a center to a child", description = "A child can have many. A center must be switched on. Adding one twice changes nothing.")
	@PutMapping("/{id}/centers/{centerId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun addCenter(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long, @PathVariable centerId: Long) =
		memberships.addCenter(jwt.userId, StudentKind.CHILD, id, centerId)

	@Operation(summary = "Remove a teacher from a child")
	@DeleteMapping("/{id}/teachers/{teacherId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun removeTeacher(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long, @PathVariable teacherId: Long) =
		memberships.removeTeacher(jwt.userId, StudentKind.CHILD, id, teacherId)

	@Operation(summary = "Remove a center from a child")
	@DeleteMapping("/{id}/centers/{centerId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun removeCenter(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long, @PathVariable centerId: Long) =
		memberships.removeCenter(jwt.userId, StudentKind.CHILD, id, centerId)
}
