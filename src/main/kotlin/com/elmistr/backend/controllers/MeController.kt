package com.elmistr.backend.controllers

import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.StudentResponse
import com.elmistr.backend.requests.LinkSocialAccountRequest
import com.elmistr.backend.requests.ChangePasswordRequest
import com.elmistr.backend.requests.ChangePhoneRequest
import com.elmistr.backend.requests.PhoneRequest
import com.elmistr.backend.requests.UpdateProfileRequest
import com.elmistr.backend.requests.UpdateSubjectsRequest
import com.elmistr.backend.responses.DeviceResponse
import com.elmistr.backend.responses.MessageResponse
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
import com.elmistr.backend.responses.MembershipsResponse
import com.elmistr.backend.responses.StudyGroupResponse
import com.elmistr.backend.enums.StudentKind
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
) : BaseController() {
	@Operation(summary = "Get my account")
	@GetMapping
	fun me(@AuthenticationPrincipal jwt: Jwt): UserResponse = userService.get(jwt.userId)

	@Operation(summary = "Update my details", description = "Fields left out are not changed, and an empty `email` removes it. `relation` and `grade` are only for users: `grade` is for one who studies, and an empty one removes it. Only admins may send `phone`: everyone else confirms a new number with a code, at `PUT /api/me/phone`.")
	@PatchMapping
	fun update(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: UpdateProfileRequest): UserResponse =
		userService.updateOwnProfile(jwt.userId, request)

	@Operation(summary = "Replace the subjects I teach", description = "Only for teachers.")
	@PutMapping("/subjects")
	@PreAuthorize("hasAuthority('MY_TEACHING_UPDATE')")
	fun updateSubjects(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: UpdateSubjectsRequest): UserResponse =
		userService.updateSubjects(jwt.userId, request.subjects)

	@Operation(summary = "Send a code to my new phone number", description = "The same limits as the other codes.")
	@PostMapping("/phone/code")
	@ResponseStatus(HttpStatus.ACCEPTED)
	fun sendPhoneCode(@Valid @RequestBody request: PhoneRequest, @Parameter(hidden = true) locale: Locale): MessageResponse {
		authService.sendPhoneChangeCode(request.phone, locale.language)
		return message("message.CODE_SENT", locale)
	}

	@Operation(summary = "Change my phone number", description = "Needs the code sent to the new number. If a teacher added children to this number before, they move to my account.")
	@PutMapping("/phone")
	fun changePhone(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: ChangePhoneRequest): UserResponse =
		authService.changePhone(jwt.userId, request)

	@Operation(summary = "Change my password", description = "This device stays signed in.")
	@PutMapping("/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	fun changePassword(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: ChangePasswordRequest) =
		userService.changePassword(jwt.userId, jwt.sessionId, request)

	@Operation(summary = "List my signed-in devices", description = "`current` marks this device.")
	@GetMapping("/devices")
	fun devices(@AuthenticationPrincipal jwt: Jwt): List<DeviceResponse> = refreshTokens.devices(jwt.userId, jwt.sessionId)

	@Operation(summary = "Sign out a device", description = "It loses access within 15 minutes, when its access token expires.")
	@DeleteMapping("/devices/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	fun signOutDevice(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: String) = refreshTokens.signOutDevice(jwt.userId, id)

	@Operation(summary = "Link a social account to my account")
	@PostMapping("/social-accounts")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	fun linkSocialAccount(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: LinkSocialAccountRequest) =
		authService.linkSocialAccount(jwt.userId, request)

	@Operation(
		summary = "List my students",
		description = "For teachers and center accounts: the users and children who learn with them, without phone numbers or emails. " +
			"A center also gets everyone in the groups that meet there. `managedBy` is only for a center's own students. " +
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
	): PageResponse<StudentResponse> = memberships.ownStudents(jwt.userId, search, page, size, sort)

	@Operation(summary = "List the teachers and centers I learn with")
	@GetMapping("/memberships")
	@PreAuthorize("hasAuthority('MY_MEMBERSHIPS_READ')")
	fun memberships(@AuthenticationPrincipal jwt: Jwt): MembershipsResponse = memberships.ofUser(jwt.userId)

	@Operation(summary = "List the groups I am in", description = "With the teacher, session, lesson times and price of each. The latest first, also in sessions that have ended.")
	@GetMapping("/study-groups")
	@PreAuthorize("hasAuthority('MY_MEMBERSHIPS_READ')")
	fun studyGroups(@AuthenticationPrincipal jwt: Jwt): List<StudyGroupResponse> = groups.ofStudent(StudentKind.USER, jwt.userId)
}
