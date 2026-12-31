package com.elmistr.backend.services

import com.elmistr.backend.enums.App
import com.elmistr.backend.repositories.CenterRepository
import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.entities.Device
import com.elmistr.backend.entities.RefreshToken
import com.elmistr.backend.entities.SocialAccount
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.CodePurpose
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.ForbiddenException
import com.elmistr.backend.exceptions.UnauthorizedException
import com.elmistr.backend.repositories.SocialAccountRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.repositories.findAllByIdentifier
import com.elmistr.backend.repositories.findByIdentifier
import com.elmistr.backend.repositories.findByPhone
import com.elmistr.backend.requests.LinkSocialAccountRequest
import com.elmistr.backend.requests.DeviceRequest
import com.elmistr.backend.requests.LoginRequest
import com.elmistr.backend.requests.MobileLoginRequest
import com.elmistr.backend.requests.PhoneRequest
import com.elmistr.backend.requests.RefreshRequest
import com.elmistr.backend.requests.SocialLoginRequest
import com.elmistr.backend.requests.ChangePhoneRequest
import com.elmistr.backend.requests.CodeLoginRequest
import com.elmistr.backend.requests.RegisterUserRequest
import com.elmistr.backend.requests.RegisterTeacherRequest
import com.elmistr.backend.requests.SendCodeRequest
import com.elmistr.backend.responses.AuthResponse
import com.elmistr.backend.responses.MobileAuthResponse
import com.elmistr.backend.responses.TokenResponse
import com.elmistr.backend.responses.UserResponse
import com.elmistr.backend.responses.toMobileResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.services.social.SocialIdentity
import com.elmistr.backend.services.social.SocialIdentityResolver
import java.time.Instant
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

@Service
class AuthService(
	private val users: UserRepository,
	private val centers: CenterRepository,
	private val socialAccounts: SocialAccountRepository,
	private val userService: UserService,
	private val subjectService: SubjectService,
	private val accessTokens: AccessTokenService,
	private val refreshTokens: RefreshTokenService,
	private val phoneCodes: PhoneCodeService,
	private val oneTime: OneTimeCodes,
	private val socialIdentities: SocialIdentityResolver,
	private val passwordEncoder: PasswordEncoder,
	transaction: TransactionTemplate,
) : TransactionalService(transaction) {
	/** Checked when no account matches, so response time does not reveal which accounts exist. */
	private val unusedHash: String = checkNotNull(passwordEncoder.encode("no such account"))

	fun registerUser(request: RegisterUserRequest): AuthResponse = register(
		RoleName.USER, request.firstName, request.lastName, request.phone, request.code, request.password, request.deviceName,
	)

	fun registerTeacher(request: RegisterTeacherRequest): AuthResponse {
		// Before the code, so a wrong subject does not use up a guess.
		subjectService.requireActive(request.subjects)
		return register(
			RoleName.TEACHER, request.firstName, request.lastName, request.phone, request.code, request.password, request.deviceName,
		) {
			// Again, because one may have been deleted since.
			subjectService.requireActive(request.subjects)
			it.subjects = request.subjects.toMutableSet()
		}
	}

	fun sendCode(request: SendCodeRequest, language: String) {
		val phone = Identifiers.phone(request.phone)
		when (request.purpose) {
			// A number that already has an account still gets a code: only its owner then learns about the account.
			SendCodeRequest.Purpose.SIGN_UP -> phoneCodes.send(phone, CodePurpose.SIGN_UP, language, request.channel)
			SendCodeRequest.Purpose.LOGIN -> {
				val user = users.findByIdentifier(phone, request.role)
				phoneCodes.send(phone, CodePurpose.LOGIN, language, request.channel, user?.email, deliver = user != null && user.invitedAt == null && user.status != UserStatus.SUSPENDED, account = user?.id)
			}
		}
	}

	fun loginWithCode(request: CodeLoginRequest): AuthResponse {
		val phone = Identifiers.phone(request.phone)
		val account = users.findByIdentifier(phone, request.role)?.id
		val codeId = phoneCodes.check(phone, CodePurpose.LOGIN, request.code, account)
		return inTransaction {
			phoneCodes.use(codeId)
			val user = account?.let(users::findByIdOrNull)?.takeIf { it.phone == phone && it.invitedAt == null } ?: throw BadRequestException(ErrorCode.INVALID_CODE)
			if (oneTime.isFixed && user.isPrivileged()) throw BadRequestException(ErrorCode.INVALID_CODE)
			requireMaySignIn(user)
			if (phoneCodes.provesPhone(codeId)) user.phoneVerified = true
			respond(user, request.deviceName)
		}
	}

	fun sendPhoneChangeCode(request: PhoneRequest, language: String) =
		phoneCodes.send(Identifiers.phone(request.phone), CodePurpose.CHANGE_PHONE, language, request.channel)

	fun changePhone(userId: UUID, request: ChangePhoneRequest): UserResponse {
		val phone = Identifiers.phone(request.phone)
		val codeId = phoneCodes.check(phone, CodePurpose.CHANGE_PHONE, request.code)
		return inTransaction {
			phoneCodes.use(codeId)
			userService.setVerifiedPhone(userId, phone)
		}
	}

	private fun register(
		role: RoleName, firstName: String, lastName: String, rawPhone: String, code: String, password: String,
		deviceName: String?, complete: (User) -> Unit = {},
	): AuthResponse {
		val phone = Identifiers.phone(rawPhone)
		val codeId = phoneCodes.check(phone, CodePurpose.SIGN_UP, code)
		return inTransaction {
			phoneCodes.use(codeId)
			// Only users are invited. A teacher gets an account of their own, next to that of the parent.
			val invited = if (role == RoleName.USER) users.findByPhone(phone, App.USER)?.takeIf { it.invitedAt != null && it.status == UserStatus.ACTIVE } else null
			val user = if (invited != null) userService.takeOverInvited(invited, firstName, lastName, password)
			else signUp(firstName, lastName, null, phone, password, role, emailVerified = false)
			user.phoneVerified = true
			user.termsAcceptedAt = Instant.now()
			complete(user)
			respond(user, deviceName)
		}
	}

	fun login(request: LoginRequest): AuthResponse = inTransaction {
		val user = checkPassword(users.findAllByIdentifier(request.identifier), request.password)
		requireMaySignIn(user)
		respond(user, request.deviceName)
	}

	fun mobileLogin(request: MobileLoginRequest): MobileAuthResponse = inTransaction {
		// With none in this app, one in the other app, to say so.
		val accounts = users.findByIdentifier(request.identifier, request.role)?.let(::listOf) ?: users.findAllByIdentifier(request.identifier)
		val user = checkPassword(accounts, request.password)
		// Only after the password, so nobody else learns what kind of account it is.
		if (request.role.roleName !in user.roleNames()) throw ForbiddenException(ErrorCode.WRONG_APP)
		requireMaySignIn(user)
		MobileAuthResponse(user.toMobileResponse(), newTokens(user, request.device.toDevice()))
	}

	private fun DeviceRequest.toDevice() =
		Device(name.trim(), platform, osVersion?.trim()?.ifEmpty { null }, appVersion?.trim()?.ifEmpty { null })

	/** The first of these [accounts] that has this password. */
	private fun checkPassword(accounts: List<User>, password: String): User {
		if (accounts.none { it.passwordHash != null }) passwordEncoder.matches(password, unusedHash)
		return accounts.find { it.passwordHash != null && passwordEncoder.matches(password, it.passwordHash) } ?: throw UnauthorizedException(ErrorCode.BAD_CREDENTIALS)
	}

	fun socialLogin(request: SocialLoginRequest): AuthResponse {
		// Calls the provider, so it stays outside the database transaction.
		val identity = socialIdentities.resolve(request.provider, request.token)
		return inTransaction {
			val app = request.app
			val user = linkedTo(identity).find { app == null || it.isIn(app) }
			if (user != null) {
				requireMaySignIn(user)
				respond(user, request.deviceName)
			} else {
				respond(firstSocialLogin(identity, request), request.deviceName)
			}
		}
	}

	fun linkSocialAccount(userId: UUID, request: LinkSocialAccountRequest) {
		val identity = socialIdentities.resolve(request.provider, request.token)
		inTransaction {
			val user = checkNotNull(users.findByIdOrNull(userId))
			val linked = linkedTo(identity)
			if (user in linked) return@inTransaction
			if (linked.any(user::sharesAppWith)) throw ConflictException(ErrorCode.SOCIAL_ACCOUNT_IN_USE)
			link(user, identity)
		}
	}

	/** At most a teacher and a user. The teacher comes first. */
	private fun linkedTo(identity: SocialIdentity): List<User> =
		users.findAllById(socialAccounts.findByProviderAndProviderUserId(identity.provider, identity.providerUserId).map { it.userId }).sortedByDescending { it.inTeacherApp }

	fun refresh(request: RefreshRequest): AuthResponse {
		// In its own transaction: if the token was reused, revoking the sessions must be kept.
		val used = refreshTokens.consume(request.refreshToken)
		return inTransaction {
			val user = checkNotNull(users.findByIdOrNull(used.userId))
			requireMaySignIn(user)
			respond(user, replaced = used)
		}
	}

	fun logout(request: RefreshRequest) = refreshTokens.revoke(request.refreshToken)

	private fun firstSocialLogin(identity: SocialIdentity, request: SocialLoginRequest): User {
		// An address the provider has not verified proves nothing, so it is not used.
		val email = identity.email?.takeIf { identity.emailVerified }?.let(Identifiers::email)
		val existing = email?.let { users.findByIdentifier(it, request.app) }
		if (existing != null) {
			// If our copy is unverified, someone else may have registered this address with a password they
			// know. Joining the accounts would let them in, so the owner must sign in and link it instead.
			if (!existing.emailVerified) {
				throw ConflictException(ErrorCode.LINK_REQUIRED)
			}
			requireMaySignIn(existing)
			link(existing, identity)
			return existing
		}
		val role = request.role ?: throw BadRequestException(ErrorCode.ROLE_REQUIRED)
		val given = identity.name?.trim().orEmpty()
		val firstName = (request.firstName ?: given.substringBefore(' ')).trim().take(75)
		val lastName = (request.lastName ?: given.substringAfter(' ', "")).trim().take(75)
		if (firstName.isEmpty()) throw BadRequestException(ErrorCode.NAME_REQUIRED)
		return signUp(firstName, lastName, email, null, null, role, emailVerified = email != null)
			.also { link(it, identity) }
	}

	private fun link(user: User, identity: SocialIdentity) {
		val userId = user.requireId()
		if (socialAccounts.existsByUserIdAndProvider(userId, identity.provider)) {
			throw ConflictException(ErrorCode.PROVIDER_ALREADY_LINKED)
		}
		socialAccounts.saveAndFlush(SocialAccount(userId, identity.provider, identity.providerUserId, App.entries.singleOrNull(user::isIn)))
	}

	private fun signUp(
		firstName: String, lastName: String, email: String?, phone: String?, password: String?, role: RoleName, emailVerified: Boolean,
	): User {
		// Nobody can make themselves an admin.
		if (role != RoleName.USER && role != RoleName.TEACHER) throw ForbiddenException(ErrorCode.ROLE_NOT_ALLOWED)
		return userService.createAccount(firstName, lastName, email, phone, password, setOf(role), statusOfNew(role), emailVerified)
	}

	/** Anyone could claim to be a teacher, so an admin approves them first. */
	private fun statusOfNew(role: RoleName) = if (role == RoleName.TEACHER) UserStatus.PENDING_APPROVAL else UserStatus.ACTIVE

	private fun requireMaySignIn(user: User) {
		if (user.status == UserStatus.SUSPENDED) throw ForbiddenException(ErrorCode.ACCOUNT_SUSPENDED)
		if (user.managedCenterId?.let(centers::existsByIdAndActiveFalse) == true) throw ForbiddenException(ErrorCode.CENTER_NOT_ACTIVE)
	}

	private fun respond(user: User, deviceName: String? = null, replaced: RefreshToken? = null) =
		AuthResponse(user.toResponse(), newTokens(user, deviceName?.trim()?.ifEmpty { null }?.let { Device(it) }, replaced))

	private fun newTokens(user: User, device: Device?, replaced: RefreshToken? = null): TokenResponse {
		val id = user.requireId()
		val session = refreshTokens.issue(id, device, replaced)
		val access = accessTokens.issue(id, session.sessionId)
		return TokenResponse(access, session.value, accessTokens.ttlSeconds)
	}
}
