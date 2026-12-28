package com.elmistr.backend.controllers

import com.elmistr.backend.requests.LoginRequest
import com.elmistr.backend.requests.RefreshRequest
import com.elmistr.backend.requests.RegisterRequest
import com.elmistr.backend.requests.SocialLoginRequest
import com.elmistr.backend.responses.AuthResponse
import com.elmistr.backend.services.AuthService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Authentication")
@SecurityRequirements // No token needed.
@RestController
@RequestMapping("/api/auth")
class AuthController(private val authService: AuthService) {

	@Operation(summary = "Create a student, parent or teacher account", description = "Teachers get no tokens until an admin approves them.")
	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	fun register(@Valid @RequestBody request: RegisterRequest): AuthResponse = authService.register(request)

	@Operation(summary = "Sign in with an email or phone number")
	@PostMapping("/login")
	fun login(@Valid @RequestBody request: LoginRequest): AuthResponse = authService.login(request)

	@Operation(summary = "Sign in with Google, Apple or Facebook", description = "The first time, this creates an account and `role` is required.")
	@PostMapping("/social")
	fun socialLogin(@Valid @RequestBody request: SocialLoginRequest): AuthResponse = authService.socialLogin(request)

	@Operation(summary = "Exchange a refresh token for new tokens", description = "Each refresh token works once. Using one again ends all of the user's sessions.")
	@PostMapping("/refresh")
	fun refresh(@Valid @RequestBody request: RefreshRequest): AuthResponse = authService.refresh(request)

	@Operation(summary = "Sign out by revoking the refresh token")
	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	fun logout(@Valid @RequestBody request: RefreshRequest) = authService.logout(request)
}
