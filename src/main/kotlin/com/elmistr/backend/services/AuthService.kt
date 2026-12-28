package com.elmistr.backend.services

import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.entities.SocialAccount
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.ForbiddenException
import com.elmistr.backend.exceptions.UnauthorizedException
import com.elmistr.backend.repositories.SocialAccountRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.LinkSocialAccountRequest
import com.elmistr.backend.requests.LoginRequest
import com.elmistr.backend.requests.RefreshRequest
import com.elmistr.backend.requests.RegisterRequest
import com.elmistr.backend.requests.SocialLoginRequest
import com.elmistr.backend.responses.AuthResponse
import com.elmistr.backend.responses.TokenResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.services.social.SocialIdentity
import com.elmistr.backend.services.social.SocialIdentityResolver
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate

@Service
class AuthService(
	private val users: UserRepository,
	private val socialAccounts: SocialAccountRepository,
	private val userService: UserService,
	private val accessTokens: AccessTokenService,
	private val refreshTokens: RefreshTokenService,
	private val socialIdentities: SocialIdentityResolver,
	private val passwordEncoder: PasswordEncoder,
	private val transaction: TransactionTemplate,
) {
	/** Checked when no account matches, so response time does not reveal which accounts exist. */
	private val unusedHash: String = checkNotNull(passwordEncoder.encode("no such account"))

	fun register(request: RegisterRequest): AuthResponse = inTransaction {
		if (request.email == null && request.phone == null) {
			throw BadRequestException(ErrorCode.IDENTIFIER_REQUIRED)
		}
		signUp(request.fullName, request.email, request.phone, request.password, request.role, emailVerified = false)
			.let(::respond)
	}

	fun login(request: LoginRequest): AuthResponse = inTransaction {
		val user = findByIdentifier(request.identifier)
		val passwordMatches = passwordEncoder.matches(request.password, user?.passwordHash ?: unusedHash)
		if (user?.passwordHash == null || !passwordMatches) {
			throw UnauthorizedException(ErrorCode.BAD_CREDENTIALS)
		}
		requireActive(user)
		respond(user)
	}

	fun socialLogin(request: SocialLoginRequest): AuthResponse {
		// Calls the provider, so it stays outside the database transaction.
		val identity = socialIdentities.resolve(request.provider, request.token)
		return inTransaction {
			val account = socialAccounts.findByProviderAndProviderUserId(identity.provider, identity.providerUserId)
			if (account != null) {
				val user = checkNotNull(users.findByIdOrNull(account.userId))
				requireActive(user)
				respond(user)
			} else {
				respond(firstSocialLogin(identity, request))
			}
		}
	}

	fun linkSocialAccount(userId: Long, request: LinkSocialAccountRequest) {
		val identity = socialIdentities.resolve(request.provider, request.token)
		inTransaction {
			val existing = socialAccounts.findByProviderAndProviderUserId(identity.provider, identity.providerUserId)
			if (existing?.userId == userId) return@inTransaction
			if (existing != null) throw ConflictException(ErrorCode.SOCIAL_ACCOUNT_IN_USE)
			link(userId, identity)
		}
	}

	fun refresh(request: RefreshRequest): AuthResponse {
		// In its own transaction: if the token was reused, revoking the sessions must be kept.
		val userId = refreshTokens.consume(request.refreshToken)
		return inTransaction {
			val user = checkNotNull(users.findByIdOrNull(userId))
			requireActive(user)
			respond(user)
		}
	}

	fun logout(request: RefreshRequest) = refreshTokens.revoke(request.refreshToken)

	private fun firstSocialLogin(identity: SocialIdentity, request: SocialLoginRequest): User {
		// An address the provider has not verified proves nothing, so it is not used.
		val email = identity.email?.takeIf { identity.emailVerified }?.let(Identifiers::email)
		val existing = email?.let(users::findByEmail)
		if (existing != null) {
			// If our copy is unverified, someone else may have registered this address with a password they
			// know. Joining the accounts would let them in, so the owner must sign in and link it instead.
			if (!existing.emailVerified) {
				throw ConflictException(ErrorCode.LINK_REQUIRED)
			}
			requireActive(existing)
			link(existing.requireId(), identity)
			return existing
		}
		val role = request.role ?: throw BadRequestException(ErrorCode.ROLE_REQUIRED)
		val name = request.fullName ?: identity.name?.trim()?.take(150)?.ifEmpty { null }
			?: throw BadRequestException(ErrorCode.NAME_REQUIRED)
		return signUp(name, email, null, null, role, emailVerified = email != null)
			.also { link(it.requireId(), identity) }
	}

	private fun link(userId: Long, identity: SocialIdentity) {
		if (socialAccounts.existsByUserIdAndProvider(userId, identity.provider)) {
			throw ConflictException(ErrorCode.PROVIDER_ALREADY_LINKED)
		}
		socialAccounts.saveAndFlush(SocialAccount(userId, identity.provider, identity.providerUserId))
	}

	private fun signUp(
		fullName: String, email: String?, phone: String?, password: String?, role: RoleName, emailVerified: Boolean,
	): User {
		if (role.isPrivileged) throw ForbiddenException(ErrorCode.ROLE_NOT_ALLOWED)
		// Anyone could claim to be a teacher, so an admin approves them first.
		val status = if (role == RoleName.TEACHER) UserStatus.PENDING_APPROVAL else UserStatus.ACTIVE
		return userService.createAccount(fullName, email, phone, password, setOf(role), status, emailVerified)
	}

	private fun findByIdentifier(identifier: String): User? =
		if ('@' in identifier) users.findByEmail(Identifiers.email(identifier))
		else Identifiers.phoneOrNull(identifier)?.let(users::findByPhone)

	private fun requireActive(user: User) {
		when (user.status) {
			UserStatus.ACTIVE -> Unit
			UserStatus.PENDING_APPROVAL -> throw ForbiddenException(ErrorCode.ACCOUNT_PENDING)
			UserStatus.SUSPENDED -> throw ForbiddenException(ErrorCode.ACCOUNT_SUSPENDED)
		}
	}

	private fun respond(user: User): AuthResponse {
		val tokens = if (user.status == UserStatus.ACTIVE) {
			val id = user.requireId()
			TokenResponse(accessTokens.issue(id), refreshTokens.issue(id), accessTokens.ttlSeconds)
		} else null
		return AuthResponse(user.toResponse(), tokens)
	}

	private fun <T : Any> inTransaction(block: () -> T): T = checkNotNull(transaction.execute { block() })
}
