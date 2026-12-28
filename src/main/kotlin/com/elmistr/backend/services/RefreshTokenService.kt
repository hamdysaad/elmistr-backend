package com.elmistr.backend.services

import com.elmistr.backend.config.JwtProperties
import com.elmistr.backend.entities.RefreshToken
import com.elmistr.backend.exceptions.ApiException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.UnauthorizedException
import com.elmistr.backend.repositories.RefreshTokenRepository
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.HexFormat
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional
class RefreshTokenService(private val tokens: RefreshTokenRepository, private val properties: JwtProperties) {
	private val random = SecureRandom()

	fun issue(userId: Long): String {
		val value = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
		val now = Instant.now()
		tokens.save(RefreshToken(userId, hash(value), createdAt = now, expiresAt = now + properties.refreshTokenTtl))
		return value
	}

	/**
	 * Uses up a refresh token and returns its owner. A token that comes back after being used may have
	 * been stolen, so all of that user's sessions end. That must be saved even though the request fails.
	 */
	@Transactional(noRollbackFor = [ApiException::class])
	fun consume(value: String): Long {
		val token = tokens.findByTokenHash(hash(value)) ?: throw invalid()
		val now = Instant.now()
		if (token.expiresAt <= now) throw invalid()
		if (tokens.revoke(checkNotNull(token.id), now) == 0) {
			tokens.revokeAll(token.userId, now)
			throw invalid()
		}
		return token.userId
	}

	fun revoke(value: String) {
		tokens.findByTokenHash(hash(value))?.let { tokens.revoke(checkNotNull(it.id), Instant.now()) }
	}

	fun revokeAll(userId: Long) {
		tokens.revokeAll(userId, Instant.now())
	}

	private fun hash(value: String): String =
		HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.toByteArray()))

	private fun invalid() = UnauthorizedException(ErrorCode.INVALID_REFRESH_TOKEN)
}
