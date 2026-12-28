package com.elmistr.backend.controllers

import com.elmistr.backend.requests.ForgotPasswordRequest
import com.elmistr.backend.requests.LoginRequest
import com.elmistr.backend.requests.RefreshRequest
import com.elmistr.backend.requests.RegisterRequest
import com.elmistr.backend.requests.ResetPasswordRequest
import com.elmistr.backend.requests.SocialLoginRequest
import com.elmistr.backend.requests.VerifyResetCodeRequest
import com.elmistr.backend.responses.AuthResponse
import com.elmistr.backend.responses.MessageResponse
import com.elmistr.backend.responses.ResetTokenResponse
import com.elmistr.backend.services.AuthService
import com.elmistr.backend.services.PasswordResetService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import java.util.Locale
import org.springframework.context.MessageSource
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
class AuthController(
	private val authService: AuthService,
	private val passwordResetService: PasswordResetService,
	private val messages: MessageSource,
) {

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

	@Operation(
		summary = "Send a password reset code by WhatsApp",
		description = "The answer is the same whether or not the account exists. The code lasts 10 minutes. " +
			"At most one is sent per minute and five per hour.",
	)
	@PostMapping("/forgot-password")
	@ResponseStatus(HttpStatus.ACCEPTED)
	fun forgotPassword(@Valid @RequestBody request: ForgotPasswordRequest, @Parameter(hidden = true) locale: Locale): MessageResponse {
		passwordResetService.requestCode(request, locale.language)
		return MessageResponse(messages.getMessage("message.RESET_CODE_SENT", null, locale))
	}

	@Operation(
		summary = "Exchange the WhatsApp code for a reset token",
		description = "Five wrong guesses cancel the code. Only the latest code works.",
	)
	@PostMapping("/verify-reset-code")
	fun verifyResetCode(@Valid @RequestBody request: VerifyResetCodeRequest): ResetTokenResponse =
		passwordResetService.verifyCode(request)

	@Operation(
		summary = "Set a new password with the reset token",
		description = "The token works once and lasts 10 minutes. All of the user's sessions end.",
	)
	@PostMapping("/reset-password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	fun resetPassword(@Valid @RequestBody request: ResetPasswordRequest) = passwordResetService.resetPassword(request)
}
