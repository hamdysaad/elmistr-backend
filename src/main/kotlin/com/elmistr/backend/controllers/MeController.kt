package com.elmistr.backend.controllers

import com.elmistr.backend.requests.ChangePasswordRequest
import com.elmistr.backend.requests.LinkSocialAccountRequest
import com.elmistr.backend.requests.UpdateUserRequest
import com.elmistr.backend.responses.UserResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.AuthService
import com.elmistr.backend.services.UserService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/** The signed-in user's own account. */
@Tag(name = "My account")
@RestController
@RequestMapping("/api/me")
class MeController(private val userService: UserService, private val authService: AuthService) {

	@Operation(summary = "Get my account")
	@GetMapping
	fun me(@AuthenticationPrincipal jwt: Jwt): UserResponse = userService.get(jwt.userId)

	@Operation(summary = "Update my account", description = "Fields left out are not changed.")
	@PatchMapping
	fun update(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: UpdateUserRequest): UserResponse =
		userService.updateOwnProfile(jwt.userId, request)

	@Operation(summary = "Change or set my password", description = "Signs out all devices.")
	@PutMapping("/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	fun changePassword(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: ChangePasswordRequest) =
		userService.changePassword(jwt.userId, request)

	@Operation(summary = "Link a social account to my account")
	@PostMapping("/social-accounts")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	fun linkSocialAccount(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: LinkSocialAccountRequest) =
		authService.linkSocialAccount(jwt.userId, request)
}
