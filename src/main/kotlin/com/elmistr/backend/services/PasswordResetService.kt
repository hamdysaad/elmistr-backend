package com.elmistr.backend.services

import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.entities.PasswordReset
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.ApiException
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.PasswordResetRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.ForgotPasswordRequest
import com.elmistr.backend.requests.ResetPasswordRequest
import com.elmistr.backend.requests.VerifyResetCodeRequest
import com.elmistr.backend.responses.ResetTokenResponse
import com.elmistr.backend.services.codes.CodeRecipient
import com.elmistr.backend.services.codes.CodeSender
import com.elmistr.backend.services.codes.requireChannel
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.core.task.TaskExecutor
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.UUID

/** Forgotten passwords: a code, then a short-lived token that allows one password change. */
@Service
class PasswordResetService(
	private val users: UserRepository,
	private val resets: PasswordResetRepository,
	private val refreshTokens: RefreshTokenService,
	private val userService: UserService,
	private val oneTime: OneTimeCodes,
	private val sender: CodeSender,
	transaction: TransactionTemplate,
	@param:Qualifier("applicationTaskExecutor") private val executor: TaskExecutor,
) : TransactionalService(transaction) {
	private val random = SecureRandom()

	/**
	 * Behaves the same whether or not the account exists, can be reached or has reached its limit, so it cannot
	 * be used to find out who has an account. The code is sent in the background for the same reason.
	 */
	fun requestCode(request: ForgotPasswordRequest, language: String) {
		sender.requireChannel(emailToo = true, request.channel)
		val userId = findByIdentifier(request.identifier)?.id ?: return
		val code = oneTime.new()
		val reset = inTransaction { saveCode(userId, code) } ?: return
		executor.execute { sender.send(CodeRecipient(reset.phone, reset.email), code, language, request.channel) { resets.markEmailed(reset.requireId()) } }
	}

	/** A failed guess must be counted even though the request fails. */
	@Transactional(noRollbackFor = [ApiException::class])
	fun verifyCode(request: VerifyResetCodeRequest): ResetTokenResponse {
		val user = findByIdentifier(request.identifier) ?: throw invalidCode()
		val reset = resets.findFirstByUserIdOrderByIdDesc(user.requireId()) ?: throw invalidCode()
		val id = reset.requireId()
		val now = Instant.now()
		if (reset.expiresAt <= now || !isStillAllowed(user, reset)) throw invalidCode()
		if (resets.countAttempt(id, MAX_ATTEMPTS) == 0) throw invalidCode()
		if (!oneTime.sameHash(reset.codeHash, hash(codeKey(reset.userId, oneTime.latinDigits(request.code))))) throw invalidCode()

		val token = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
		if (resets.markVerified(id, now, hash(token), now + TOKEN_TTL) == 0) throw invalidCode()
		return ResetTokenResponse(token, TOKEN_TTL.toSeconds())
	}

	/** Also signs the user out everywhere, in case someone else knew the old password. */
	@Transactional
	fun resetPassword(request: ResetPasswordRequest) {
		val reset = resets.findByTokenHash(hash(request.resetToken)) ?: throw invalidToken()
		val user = users.findByIdOrNull(reset.userId) ?: throw invalidToken()
		val now = Instant.now()
		if (reset.expiresAt <= now || !isStillAllowed(user, reset)) throw invalidToken()
		if (resets.markUsed(reset.requireId(), now) == 0) throw invalidToken()
		userService.setPassword(user, request.newPassword)
		if (reset.phone != null && !reset.emailed) user.phoneVerified = true
		refreshTokens.revokeAll(reset.userId)
	}

	/** Returns null when no code may be sent. */
	private fun saveCode(userId: UUID, code: String): PasswordReset? {
		// Locked, so requests at the same moment cannot get around the limits.
		val user = users.findLockedById(userId) ?: return null
		if (user.phone == null && user.email == null) return null
		if (user.status == UserStatus.SUSPENDED || user.invitedAt != null) return null
		if (oneTime.isFixed && user.isPrivileged()) return null
		val now = Instant.now()
		if (resets.countByUserIdAndCreatedAtAfter(userId, now - RESEND_DELAY) > 0) return null
		if (resets.countByUserIdAndCreatedAtAfter(userId, now - Duration.ofHours(1)) >= MAX_PER_HOUR) return null
		return resets.save(PasswordReset(userId, user.phone, user.email, hash(codeKey(userId, code)), createdAt = now, expiresAt = now + CODE_TTL))
	}

	/** A code stops working if the account is suspended or its phone number or email changes. */
	private fun isStillAllowed(user: User, reset: PasswordReset) =
		user.status != UserStatus.SUSPENDED && user.phone == reset.phone && user.email == reset.email

	private fun findByIdentifier(identifier: String): User? =
		if ('@' in identifier) users.findByEmail(Identifiers.email(identifier))
		else Identifiers.phoneOrNull(identifier)?.let(users::findByPhone)

	private fun codeKey(userId: UUID, code: String) = "$userId:$code"

	private fun hash(value: String) = oneTime.hash("password-reset:$value")

	private fun invalidCode() = BadRequestException(ErrorCode.INVALID_RESET_CODE)
	private fun invalidToken() = BadRequestException(ErrorCode.INVALID_RESET_TOKEN)

	private companion object {
		val CODE_TTL: Duration = Duration.ofMinutes(10)
		val TOKEN_TTL: Duration = Duration.ofMinutes(10)
		val RESEND_DELAY: Duration = Duration.ofMinutes(1)
		const val MAX_ATTEMPTS = 5
		const val MAX_PER_HOUR = 5
	}
}
