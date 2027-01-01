package com.elmistr.backend.controllers

import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.StudentResponse
import com.elmistr.backend.requests.LinkSocialAccountRequest
import com.elmistr.backend.requests.ChangePasswordRequest
import com.elmistr.backend.requests.ChangePhoneRequest
import com.elmistr.backend.requests.PhoneRequest
import com.elmistr.backend.requests.UpdateProfileRequest
import com.elmistr.backend.requests.UpdateSubjectsRequest
import com.elmistr.backend.responses.DeviceResponse
import com.elmistr.backend.responses.UserResponse
import com.elmistr.backend.security.sessionId
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.AuthService
import com.elmistr.backend.services.RefreshTokenService
import com.elmistr.backend.services.UserService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import java.util.Locale
import java.util.UUID
import com.elmistr.backend.responses.MembershipsResponse
import com.elmistr.backend.responses.StudyGroupResponse
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.responses.AttendanceResponse
import com.elmistr.backend.services.GroupSessionService
import com.elmistr.backend.services.MembershipService
import com.elmistr.backend.services.TeachingGroupService

@Tag(name = "My account")
@RestController
@RequestMapping("/api/me")
@PreAuthorize("isAuthenticated()")
class MeController(
	private val userService: UserService,
	private val authService: AuthService,
	private val refreshTokens: RefreshTokenService,
	private val memberships: MembershipService,
	private val groups: TeachingGroupService,
	private val sessions: GroupSessionService,
) : BaseController() {
	@Operation(summary = "Get my account")
	@GetMapping
	fun me(@AuthenticationPrincipal jwt: Jwt): BaseResponse<UserResponse> = ok(userService.get(jwt.userId))

	@Operation(summary = "Update my details", description = "Fields left out are not changed, and an empty `email` removes it. `relation` and `grade` are only for users: `grade` is for one who studies, and an empty one removes it. Only admins may send `phone`: everyone else confirms a new number with a code, at `PUT /api/me/phone`.")
	@PatchMapping
	fun update(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: UpdateProfileRequest): BaseResponse<UserResponse> =
		ok(userService.updateOwnProfile(jwt.userId, request))

	@Operation(summary = "Replace the subjects I teach", description = "Only for teachers.")
	@PutMapping("/subjects")
	@PreAuthorize("hasAuthority('MY_TEACHING_UPDATE')")
	fun updateSubjects(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: UpdateSubjectsRequest): BaseResponse<UserResponse> =
		ok(userService.updateSubjects(jwt.userId, request.subjects))

	@Operation(summary = "Send a code to my new phone number", description = "The same limits as the other codes. Send a `channel` to choose one, for example to send it again another way.")
	@PostMapping("/phone/code")
	@ResponseStatus(HttpStatus.ACCEPTED)
	fun sendPhoneCode(@Valid @RequestBody request: PhoneRequest, @Parameter(hidden = true) locale: Locale): BaseResponse<Void> {
		authService.sendPhoneChangeCode(request, locale.language)
		return message("message.CODE_SENT", locale)
	}

	@Operation(summary = "Change my phone number", description = "Needs the code sent to the new number. If a teacher added children to this number before, they move to my account.")
	@PutMapping("/phone")
	fun changePhone(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: ChangePhoneRequest): BaseResponse<UserResponse> =
		ok(authService.changePhone(jwt.userId, request))

	@Operation(summary = "Change my password", description = "This device stays signed in.")
	@PutMapping("/password")
	fun changePassword(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: ChangePasswordRequest): BaseResponse<Void> =
		done { userService.changePassword(jwt.userId, jwt.sessionId, request) }

	@Operation(summary = "List my signed-in devices", description = "`current` marks this device.")
	@GetMapping("/devices")
	fun devices(@AuthenticationPrincipal jwt: Jwt): BaseResponse<List<DeviceResponse>> = ok(refreshTokens.devices(jwt.userId, jwt.sessionId))

	@Operation(summary = "Sign out a device", description = "It loses access within 15 minutes, when its access token expires.")
	@DeleteMapping("/devices/{id}")
	fun signOutDevice(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: String): BaseResponse<Void> = done { refreshTokens.signOutDevice(jwt.userId, id) }

	@Operation(summary = "Link a social account to my account")
	@PostMapping("/social-accounts")
	fun linkSocialAccount(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: LinkSocialAccountRequest): BaseResponse<Void> =
		done { authService.linkSocialAccount(jwt.userId, request) }

	@Operation(
		summary = "List my students",
		description = "For teachers and center accounts: the users and children who learn with them, without phone numbers or emails. " +
			"A center also gets everyone in the groups that meet there. `managedBy` is the parent: for a center only of its own students, and for a teacher who added the child only once the parent has filled it in. " +
			"`search` matches part of the name. Sort by `name` (the default) or `grade`.",
	)
	@GetMapping("/students")
	@PreAuthorize("hasAuthority('MY_STUDENTS_READ')")
	fun students(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) search: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@RequestParam(required = false) sort: String?,
	): BaseResponse<PageResponse<StudentResponse>> = ok(memberships.ownStudents(jwt.userId, search, page, size, sort))

	@Operation(summary = "List the teachers and centers I learn with")
	@GetMapping("/memberships")
	@PreAuthorize("hasAuthority('MY_MEMBERSHIPS_READ')")
	fun memberships(@AuthenticationPrincipal jwt: Jwt): BaseResponse<MembershipsResponse> = ok(memberships.ofUser(jwt.userId))

	@Operation(summary = "List the groups I am in", description = "With the teacher, season, lesson times and price of each. The latest first, also in seasons that have ended.")
	@GetMapping("/study-groups")
	@PreAuthorize("hasAuthority('MY_MEMBERSHIPS_READ')")
	fun studyGroups(@AuthenticationPrincipal jwt: Jwt): BaseResponse<List<StudyGroupResponse>> = ok(groups.ofStudent(StudentKind.USER, jwt.userId))

	@Operation(summary = "Get my attendance", description = "For a user who studies: the sessions with all teachers, the latest first, with the totals. With `teacherId`, only those with that teacher. The marks, behavior and report of a session show once the teacher has sent its report.")
	@GetMapping("/attendance")
	@PreAuthorize("hasAuthority('MY_MEMBERSHIPS_READ')")
	fun attendance(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) teacherId: UUID?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<AttendanceResponse> = ok(sessions.ofStudent(StudentKind.USER, jwt.userId, page, size, withNotes = false, teacherId = teacherId))
}
