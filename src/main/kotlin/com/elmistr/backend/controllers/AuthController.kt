package com.elmistr.backend.controllers

import com.elmistr.backend.enums.CodeUse
import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.requests.ForgotPasswordRequest
import com.elmistr.backend.requests.LoginRequest
import com.elmistr.backend.requests.MobileLoginRequest
import com.elmistr.backend.requests.RefreshRequest
import com.elmistr.backend.requests.ResetPasswordRequest
import com.elmistr.backend.requests.SocialLoginRequest
import com.elmistr.backend.requests.VerifyResetCodeRequest
import com.elmistr.backend.requests.CodeLoginRequest
import com.elmistr.backend.requests.RegisterTeacherRequest
import com.elmistr.backend.requests.RegisterUserRequest
import com.elmistr.backend.requests.SendCodeRequest
import com.elmistr.backend.responses.AuthResponse
import com.elmistr.backend.responses.MobileAuthResponse
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.ResetTokenResponse
import com.elmistr.backend.services.AuthService
import com.elmistr.backend.services.PasswordResetService
import com.elmistr.backend.services.codes.CodeSender
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import java.util.Locale
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.security.access.prepost.PreAuthorize

@Tag(name = "Authentication")
@SecurityRequirements // No token needed.
@PreAuthorize("permitAll()")
@RestController
@RequestMapping("/api/auth")
class AuthController(
	private val authService: AuthService,
	private val passwordResetService: PasswordResetService,
	private val codeSender: CodeSender,
) : BaseController() {

	@Operation(
		summary = "List the channels that can send a code",
		description = "The first one is used when no channel is chosen. Offer them for sending a code again. The list is the same for everyone, so it says nothing about an account.",
	)
	@GetMapping("/codes/channels")
	fun codeChannels(@RequestParam purpose: CodeUse): BaseResponse<List<OtpChannel>> = ok(codeSender.channels(purpose.emailToo))

	@Operation(
		summary = "Send a sign-up or login code",
		description = "The code lasts 5 minutes and allows five guesses. One a minute and five an hour for each number. " +
			"An admin decides whether it goes by WhatsApp or SMS. A login code may also go to the email of the account. " +
			"Without a `channel` the first one that works is used. A chosen `channel` is the only one used. " +
			"For `LOGIN` the answer is the same whether or not the number has an account, and `role` says for which app it is.",
	)
	@PostMapping("/codes")
	@ResponseStatus(HttpStatus.ACCEPTED)
	fun sendCode(@Valid @RequestBody request: SendCodeRequest, @Parameter(hidden = true) locale: Locale): BaseResponse<Void> {
		authService.sendCode(request, locale.language)
		val key = if (request.purpose == SendCodeRequest.Purpose.LOGIN) "message.LOGIN_CODE_SENT" else "message.CODE_SENT"
		return message(key, locale)
	}

	@Operation(summary = "Create a user account", description = "Needs a `SIGN_UP` code.")
	@PostMapping("/register/user")
	@ResponseStatus(HttpStatus.CREATED)
	fun registerUser(@Valid @RequestBody request: RegisterUserRequest): BaseResponse<AuthResponse> = ok(authService.registerUser(request))

	@Operation(
		summary = "Create a teacher account",
		description = "Needs a `SIGN_UP` code. The teacher is signed in with status `PENDING_APPROVAL` until an admin approves them.",
	)
	@PostMapping("/register/teacher")
	@ResponseStatus(HttpStatus.CREATED)
	fun registerTeacher(@Valid @RequestBody request: RegisterTeacherRequest): BaseResponse<AuthResponse> = ok(authService.registerTeacher(request))

	@Operation(summary = "Sign in with a code", description = "Needs a `LOGIN` code that was asked for with the same `role`.")
	@PostMapping("/login-with-code")
	fun loginWithCode(@Valid @RequestBody request: CodeLoginRequest): BaseResponse<AuthResponse> = ok(authService.loginWithCode(request))

	@Operation(summary = "Sign in with Google, Apple or Facebook", description = "Off until a provider is configured. `role` says for which app it is, like in the other sign-ins. The first time in an app, this creates an account there and `role` is required.")
	@PostMapping("/social")
	fun socialLogin(@Valid @RequestBody request: SocialLoginRequest): BaseResponse<AuthResponse> = ok(authService.socialLogin(request))

	@Operation(summary = "Sign in with an email or phone number")
	@PostMapping("/login")
	fun login(@Valid @RequestBody request: LoginRequest): BaseResponse<AuthResponse> = ok(authService.login(request))

	@Operation(
		summary = "Sign in to the teacher or parent app",
		description = "`role` says which app it is: `TEACHER` for the teacher app, `USER` for the parent app. " +
			"An account without that role is refused with `WRONG_APP`. The user has only what the apps need. " +
			"`device` is shown in `GET /api/me/devices`. " +
			"A teacher with status `PENDING_APPROVAL` can sign in.",
	)
	@PostMapping("/login/mobile")
	fun mobileLogin(@Valid @RequestBody request: MobileLoginRequest): BaseResponse<MobileAuthResponse> = ok(authService.mobileLogin(request))

	@Operation(summary = "Exchange a refresh token for new tokens", description = "Each refresh token works once. Using one again ends all of the user's sessions.")
	@PostMapping("/refresh")
	fun refresh(@Valid @RequestBody request: RefreshRequest): BaseResponse<AuthResponse> = ok(authService.refresh(request))

	@Operation(summary = "Sign out by revoking the refresh token")
	@PostMapping("/logout")
	fun logout(@Valid @RequestBody request: RefreshRequest): BaseResponse<Void> = done { authService.logout(request) }

	@Operation(
		summary = "Send a password reset code",
		description = "It goes to the phone number or the email of the account, as an admin decides. The answer is the same whether or not the account exists. The code lasts 10 minutes. " +
			"Without a `channel` the first one that works is used. A chosen `channel` is the only one used. " +
			"At most one is sent per minute and five per hour. " +
			"A phone number or email can have an account in each app, so the apps send their `role` here and with the code.",
	)
	@PostMapping("/forgot-password")
	@ResponseStatus(HttpStatus.ACCEPTED)
	fun forgotPassword(@Valid @RequestBody request: ForgotPasswordRequest, @Parameter(hidden = true) locale: Locale): BaseResponse<Void> {
		passwordResetService.requestCode(request, locale.language)
		return message("message.RESET_CODE_SENT", locale)
	}

	@Operation(
		summary = "Exchange the code for a reset token",
		description = "Five wrong guesses cancel the code. Only the latest code works.",
	)
	@PostMapping("/verify-reset-code")
	fun verifyResetCode(@Valid @RequestBody request: VerifyResetCodeRequest): BaseResponse<ResetTokenResponse> =
		ok(passwordResetService.verifyCode(request))

	@Operation(
		summary = "Set a new password with the reset token",
		description = "The token works once and lasts 10 minutes. All of the user's sessions end.",
	)
	@PostMapping("/reset-password")
	fun resetPassword(@Valid @RequestBody request: ResetPasswordRequest): BaseResponse<Void> = done { passwordResetService.resetPassword(request) }
}
