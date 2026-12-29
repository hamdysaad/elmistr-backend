package com.elmistr.backend.controllers

import com.elmistr.backend.requests.UpdateTeacherProfileRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.TeacherProfileResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.TeacherProfileService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Teacher profile")
@RestController
@RequestMapping("/api/me/teacher/profile")
class TeacherProfileController(private val profiles: TeacherProfileService) : BaseController() {

	@Operation(summary = "Get my teacher profile")
	@GetMapping
	@PreAuthorize("hasAuthority('MY_TEACHING_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt): BaseResponse<TeacherProfileResponse> = ok(profiles.get(jwt.userId))

	@Operation(
		summary = "Update my teacher profile",
		description = "Fields left out are not changed, and an empty `about` removes it. `grades` replaces the whole list, " +
			"and the prices of a removed grade are deleted. Subjects are changed with `PUT /api/me/subjects`.",
	)
	@PatchMapping
	@PreAuthorize("hasAuthority('MY_TEACHING_UPDATE')")
	fun update(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: UpdateTeacherProfileRequest): BaseResponse<TeacherProfileResponse> =
		ok(profiles.update(jwt.userId, request))
}
