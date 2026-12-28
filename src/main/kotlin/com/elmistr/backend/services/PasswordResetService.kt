package com.elmistr.backend.services

import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.config.JwtProperties
import com.elmistr.backend.entities.PasswordReset
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.ApiException
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.ServiceUnavailableException
import com.elmistr.backend.repositories.PasswordResetRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.ForgotPasswordRequest
import com.elmistr.backend.requests.ResetPasswordRequest
import com.elmistr.backend.requests.VerifyResetCodeRequest
import com.elmistr.backend.responses.ResetTokenResponse
import com.elmistr.backend.services.whatsapp.CodeSender
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.core.task.TaskExecutor
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.HexFormat
import java.util.Locale
import javax.crypto.Mac

/** Forgotten passwords: a code by WhatsApp, then a short-lived token that allows one password change. */
@Service
class PasswordResetService(
	private val users: UserRepository,
	private val resets: PasswordResetRepository,
	private val refreshTokens: RefreshTokenService,
	private val passwordEncoder: PasswordEncoder,
	private val sender: CodeSender,
	private val jwt: JwtProperties,
	private val transaction: TransactionTemplate,
	@param:Qualifier("applicationTaskExecutor") private val executor: TaskExecutor,
) {
	private val random = SecureRandom()

	/**
	 * Behaves the same whether or not the account exists, has a phone or has reached its limit, so it cannot
	 * be used to find out who has an account. The code is sent in the background for the same reason.
	 */
	fun requestCode(request: ForgotPasswordRequest, language: String) {
		if (!sender.isAvailable) throw ServiceUnavailableException(ErrorCode.RESET_UNAVAILABLE)
		val userId = findByIdentifier(request.identifier)?.id ?: return
		val code = "%06d".format(Locale.ROOT, random.nextInt(1_000_000))
		val phone = transaction.execute { saveCode(userId, code) } ?: return
		executor.execute { sender.send(phone, code, language) }
	}

	/** A failed guess must be counted even though the request fails. */
	@Transactional(noRollbackFor = [ApiException::class])
	fun verifyCode(request: VerifyResetCodeRequest): ResetTokenResponse {
		val user = findByIdentifier(request.identifier) ?: throw invalidCode()
		val reset = resets.findFirstByUserIdOrderByIdDesc(user.requireId()) ?: throw invalidCode()
		val id = checkNotNull(reset.id)
		val now = Instant.now()
		if (reset.expiresAt <= now || !isStillAllowed(user, reset)) throw invalidCode()
		if (resets.countAttempt(id, MAX_ATTEMPTS) == 0) throw invalidCode()
		if (!sameHash(reset.codeHash, hash(codeKey(reset.userId, latinDigits(request.code))))) throw invalidCode()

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
		if (resets.markUsed(checkNotNull(reset.id), now) == 0) throw invalidToken()
		user.passwordHash = passwordEncoder.encode(request.newPassword)
		user.phoneVerified = true
		refreshTokens.revokeAll(reset.userId)
	}

	/** Returns the phone to send to, or null when no code may be sent. */
	private fun saveCode(userId: Long, code: String): String? {
		// Locked, so requests at the same moment cannot get around the limits.
		val user = users.findLockedById(userId) ?: return null
		val phone = user.phone ?: return null
		if (user.status == UserStatus.SUSPENDED) return null
		val now = Instant.now()
		if (resets.countByUserIdAndCreatedAtAfter(userId, now - RESEND_DELAY) > 0) return null
		if (resets.countByUserIdAndCreatedAtAfter(userId, now - Duration.ofHours(1)) >= MAX_PER_HOUR) return null
		resets.save(PasswordReset(userId, phone, hash(codeKey(userId, code)), createdAt = now, expiresAt = now + CODE_TTL))
		return phone
	}

	/** A code stops working if the account is suspended or its phone number changes. */
	private fun isStillAllowed(user: User, reset: PasswordReset) =
		user.status != UserStatus.SUSPENDED && user.phone == reset.phone

	private fun findByIdentifier(identifier: String): User? =
		if ('@' in identifier) users.findByEmail(Identifiers.email(identifier))
		else Identifiers.phoneOrNull(identifier)?.let(users::findByPhone)

	/** Arabic keyboards can type ٤٥٦ instead of 456. */
	private fun latinDigits(code: String): String =
		code.filterNot { it.isWhitespace() }.map { if (it.isDigit()) '0' + it.digitToInt() else it }.joinToString("")

	private fun codeKey(userId: Long, code: String) = "$userId:$code"

	/** Keyed, because a plain hash of six digits could be reversed by trying them all. */
	private fun hash(value: String): String = Mac.getInstance("HmacSHA256").run {
		init(jwt.key)
		HexFormat.of().formatHex(doFinal("password-reset:$value".toByteArray()))
	}

	private fun sameHash(a: String, b: String) = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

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
