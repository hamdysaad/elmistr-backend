package com.elmistr.backend.controllers

import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.SessionStatus
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.requests.CreateUserRequest
import com.elmistr.backend.requests.RejectTeacherRequest
import com.elmistr.backend.requests.UpdateRolesRequest
import com.elmistr.backend.requests.UpdateStatusRequest
import com.elmistr.backend.requests.UpdateTeachingRequest
import com.elmistr.backend.requests.UpdateUserRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.ChildResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PlacesAndPricesResponse
import com.elmistr.backend.responses.TeacherFileResponse
import com.elmistr.backend.responses.TeacherProfileResponse
import com.elmistr.backend.responses.UserResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.ChildService
import com.elmistr.backend.services.PlacesAndPricesService
import com.elmistr.backend.services.TeacherProfileService
import com.elmistr.backend.services.TeacherReviewService
import com.elmistr.backend.services.UserService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.responses.AttendanceResponse
import com.elmistr.backend.responses.GroupDetailsResponse
import com.elmistr.backend.responses.MembershipsResponse
import com.elmistr.backend.responses.SeasonDetailsResponse
import com.elmistr.backend.responses.SeasonResponse
import com.elmistr.backend.responses.SessionDetailsResponse
import com.elmistr.backend.responses.SessionResponse
import com.elmistr.backend.responses.StudentResponse
import com.elmistr.backend.responses.StudyGroupResponse
import com.elmistr.backend.services.GroupSessionService
import com.elmistr.backend.services.MembershipService
import com.elmistr.backend.services.TeachingGroupService
import com.elmistr.backend.services.SeasonService
import com.elmistr.backend.services.SessionFilter
import org.springframework.web.bind.annotation.DeleteMapping
import java.time.LocalDate
import java.util.UUID

@Tag(name = "Users")
@RestController
@RequestMapping("/api/users")
class UserController(
	private val userService: UserService,
	private val children: ChildService,
	private val reviews: TeacherReviewService,
	private val teacherProfiles: TeacherProfileService,
	private val placesAndPrices: PlacesAndPricesService,
	private val memberships: MembershipService,
	private val seasons: SeasonService,
	private val groups: TeachingGroupService,
	private val sessions: GroupSessionService,
) : BaseController() {

	@Operation(summary = "Search users", description = "`search` matches part of the name, email or phone number. " +
		"`awaitingReview=true` lists the teachers waiting for approval. " + PAGING +
		" Sort by `name`, `email`, `status`, `createdAt` or `reviewRequestedAt`. Newest first by default.")
	@GetMapping
	@PreAuthorize("hasAuthority('USER_READ')")
	fun search(
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) role: RoleName?,
		@RequestParam(required = false) status: UserStatus?,
		@RequestParam(defaultValue = "false") awaitingReview: Boolean,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@RequestParam(required = false) sort: String?,
	): BaseResponse<PageResponse<UserResponse>> = ok(userService.search(search, role, status, awaitingReview, page, size, sort))

	@Operation(summary = "Get a user")
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('USER_READ')")
	fun get(@PathVariable id: UUID): BaseResponse<UserResponse> = ok(userService.get(id))

	@Operation(summary = "List a user's children")
	@GetMapping("/{id}/children")
	@PreAuthorize("hasAuthority('CHILD_READ')")
	fun children(@PathVariable id: UUID): BaseResponse<List<ChildResponse>> = ok(children.listForAdmin(id))

	@Operation(summary = "Get a teacher's profile")
	@GetMapping("/{id}/teacher-profile")
	@PreAuthorize("hasAuthority('USER_READ')")
	fun teacherProfile(@PathVariable id: UUID): BaseResponse<TeacherProfileResponse> = ok(teacherProfiles.get(id))

	@Operation(
		summary = "Replace a teacher's subjects and grades",
		description = "A teacher can have many of each. The prices of a removed grade are deleted.",
	)
	@PutMapping("/{id}/teaching")
	@PreAuthorize("hasAuthority('TEACHING_UPDATE')")
	fun updateTeaching(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@Valid @RequestBody request: UpdateTeachingRequest,
	): BaseResponse<TeacherProfileResponse> = ok(teacherProfiles.updateTeachingByAdmin(jwt.userId, id, request))

	@Operation(summary = "Get where a teacher teaches and their prices")
	@GetMapping("/{id}/places-and-prices")
	@PreAuthorize("hasAuthority('USER_READ')")
	fun placesAndPrices(@PathVariable id: UUID): BaseResponse<PlacesAndPricesResponse> = ok(placesAndPrices.get(id))

	@Operation(summary = "List a teacher's seasons", description = "The latest first. Empty for someone who is not a teacher.")
	@GetMapping("/{id}/seasons")
	@PreAuthorize("hasAuthority('USER_READ')")
	fun seasons(@PathVariable id: UUID): BaseResponse<List<SeasonResponse>> = ok(seasons.listForAdmin(id))

	@Operation(summary = "Get a teacher's season with its groups")
	@GetMapping("/{id}/seasons/{seasonId}")
	@PreAuthorize("hasAuthority('USER_READ')")
	fun season(@PathVariable id: UUID, @PathVariable seasonId: UUID): BaseResponse<SeasonDetailsResponse> = ok(seasons.get(id, seasonId))

	@Operation(summary = "Get a teacher's group with its students")
	@GetMapping("/{id}/groups/{groupId}")
	@PreAuthorize("hasAuthority('USER_READ') and hasAuthority('MEMBERSHIP_READ')")
	fun group(@PathVariable id: UUID, @PathVariable groupId: UUID): BaseResponse<GroupDetailsResponse> = ok(groups.get(id, groupId))

	@Operation(summary = "List a teacher's sessions", description = "The lessons that were started, the latest first. `search` matches part of the name of the group. `from` and `to` are the first and last day.")
	@GetMapping("/{id}/sessions")
	@PreAuthorize("hasAuthority('USER_READ')")
	fun sessions(
		@PathVariable id: UUID,
		@RequestParam(required = false) seasonId: UUID?,
		@RequestParam(required = false) groupId: UUID?,
		@RequestParam(required = false) status: SessionStatus?,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) grade: String?,
		@RequestParam(required = false) from: LocalDate?,
		@RequestParam(required = false) to: LocalDate?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<SessionResponse>> = ok(sessions.listForAdmin(id, SessionFilter(seasonId, groupId, status, search, grade, from, to), page, size))

	@Operation(summary = "Get a teacher's session with the attendance of its students")
	@GetMapping("/{id}/sessions/{sessionId}")
	@PreAuthorize("hasAuthority('USER_READ') and hasAuthority('MEMBERSHIP_READ')")
	fun session(@PathVariable id: UUID, @PathVariable sessionId: UUID): BaseResponse<SessionDetailsResponse> = ok(sessions.get(id, sessionId))

	@Operation(summary = "Get the attendance of a user who studies", description = "Their sessions with all teachers, the latest first, with the totals.")
	@GetMapping("/{id}/attendance")
	@PreAuthorize("hasAuthority('USER_READ') and hasAuthority('MEMBERSHIP_READ')")
	fun attendance(
		@PathVariable id: UUID,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<AttendanceResponse> = ok(sessions.ofStudent(StudentKind.USER, id, page, size, withNotes = true))

	@Operation(summary = "List the groups a user is in", description = "With the teacher and season of each. The latest first, also in seasons that have ended.")
	@GetMapping("/{id}/study-groups")
	@PreAuthorize("hasAuthority('USER_READ') and hasAuthority('MEMBERSHIP_READ')")
	fun studyGroups(@PathVariable id: UUID): BaseResponse<List<StudyGroupResponse>> = ok(groups.ofStudent(StudentKind.USER, id))

	@Operation(summary = "List a teacher's photo, ID and certificates")
	@GetMapping("/{id}/files")
	@PreAuthorize("hasAuthority('TEACHER_REVIEW')")
	fun files(@PathVariable id: UUID): BaseResponse<List<TeacherFileResponse>> = ok(reviews.listForAdmin(id))

	@Operation(summary = "Download a teacher's file")
	@GetMapping("/{id}/files/{fileId}")
	@PreAuthorize("hasAuthority('TEACHER_REVIEW')")
	fun file(@PathVariable id: UUID, @PathVariable fileId: UUID): ResponseEntity<ByteArray> = file(reviews.read(id, fileId))

	@Operation(
		summary = "Mark a teacher's file as checked",
		description = "For certificates added after approval: approving a teacher checks the files they already sent.",
	)
	@PostMapping("/{id}/files/{fileId}/check")
	@PreAuthorize("hasAuthority('TEACHER_REVIEW')")
	fun checkFile(@PathVariable id: UUID, @PathVariable fileId: UUID): BaseResponse<TeacherFileResponse> = ok(reviews.markChecked(id, fileId))

	@Operation(summary = "Create a user", description = "Only a super admin can create admins.")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('USER_CREATE')")
	fun create(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: CreateUserRequest): BaseResponse<UserResponse> =
		ok(userService.createByAdmin(jwt.userId, request))

	@Operation(summary = "Update a user", description = "Fields left out are not changed.")
	@PatchMapping("/{id}")
	@PreAuthorize("hasAuthority('USER_UPDATE')")
	fun update(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@Valid @RequestBody request: UpdateUserRequest,
	): BaseResponse<UserResponse> = ok(userService.updateByAdmin(jwt.userId, id, request))

	@Operation(summary = "Approve, suspend or reactivate a user")
	@PutMapping("/{id}/status")
	@PreAuthorize("hasAuthority('USER_STATUS_UPDATE')")
	fun updateStatus(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@Valid @RequestBody request: UpdateStatusRequest,
	): BaseResponse<UserResponse> = ok(userService.updateStatus(jwt.userId, id, request.status))

	@Operation(
		summary = "Turn down a teacher's photo or ID",
		description = "Only for a teacher who has sent them for review. " +
			"The account stays pending, and the teacher sees the reason and can send them again.",
	)
	@PostMapping("/{id}/reject")
	@PreAuthorize("hasAuthority('TEACHER_REVIEW')")
	fun rejectTeacher(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@Valid @RequestBody request: RejectTeacherRequest,
	): BaseResponse<UserResponse> = ok(userService.rejectTeacher(jwt.userId, id, request.reason))

	@Operation(summary = "Replace the roles of a user")
	@PutMapping("/{id}/roles")
	@PreAuthorize("hasAuthority('USER_ROLE_ASSIGN')")
	fun updateRoles(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@Valid @RequestBody request: UpdateRolesRequest,
	): BaseResponse<UserResponse> = ok(userService.updateRoles(jwt.userId, id, request.roles))

	@Operation(summary = "List the teachers and centers a user learns with")
	@GetMapping("/{id}/memberships")
	@PreAuthorize("hasAuthority('MEMBERSHIP_READ')")
	fun memberships(@PathVariable id: UUID): BaseResponse<MembershipsResponse> = ok(memberships.ofUser(id))

	@Operation(summary = "Add a teacher to a user", description = "A user can have many. A teacher must be approved. Adding one twice changes nothing.")
	@PutMapping("/{id}/teachers/{teacherId}")
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun addTeacher(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable teacherId: UUID): BaseResponse<Void> =
		done { memberships.addTeacher(jwt.userId, StudentKind.USER, id, teacherId) }

	@Operation(summary = "Add a center to a user", description = "A user can have many. A center must be switched on. Adding one twice changes nothing.")
	@PutMapping("/{id}/centers/{centerId}")
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun addCenter(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable centerId: UUID): BaseResponse<Void> =
		done { memberships.addCenter(jwt.userId, StudentKind.USER, id, centerId) }

	@Operation(summary = "Remove a teacher from a user")
	@DeleteMapping("/{id}/teachers/{teacherId}")
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun removeTeacher(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable teacherId: UUID): BaseResponse<Void> =
		done { memberships.removeTeacher(jwt.userId, StudentKind.USER, id, teacherId) }

	@Operation(summary = "Remove a center from a user")
	@DeleteMapping("/{id}/centers/{centerId}")
	@PreAuthorize("hasAuthority('MEMBERSHIP_UPDATE')")
	fun removeCenter(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable centerId: UUID): BaseResponse<Void> =
		done { memberships.removeCenter(jwt.userId, StudentKind.USER, id, centerId) }

	@Operation(summary = "List a teacher's students", description = "`search` matches part of the name, and `grade` is a code. Users and children, in order of name.")
	@GetMapping("/{id}/students")
	@PreAuthorize("hasAuthority('MEMBERSHIP_READ')")
	fun students(
		@PathVariable id: UUID,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) grade: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<StudentResponse>> = ok(memberships.studentsOfTeacher(id, search, grade, page, size))
}
