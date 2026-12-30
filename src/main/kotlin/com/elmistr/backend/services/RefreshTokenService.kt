package com.elmistr.backend.services

import com.elmistr.backend.config.JwtProperties
import com.elmistr.backend.entities.Device
import com.elmistr.backend.entities.RefreshToken
import com.elmistr.backend.exceptions.ApiException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.exceptions.UnauthorizedException
import com.elmistr.backend.repositories.RefreshTokenRepository
import com.elmistr.backend.responses.DeviceResponse
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.HexFormat
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional
class RefreshTokenService(private val tokens: RefreshTokenRepository, private val properties: JwtProperties) : BaseService() {
	private val random = SecureRandom()

	/** [replaced] is the token this one replaces, or null for a new sign-in. */
	fun issue(userId: UUID, device: Device?, replaced: RefreshToken? = null): Issued {
		val value = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
		val now = Instant.now()
		val sessionId = replaced?.sessionId ?: UUID.randomUUID().toString()
		tokens.save(
			RefreshToken(
				userId, hash(value), createdAt = now, expiresAt = now + properties.refreshTokenTtl,
				sessionId = sessionId,
				device = if (replaced != null) replaced.device else device,
				signedInAt = if (replaced != null) replaced.signedInAt else now,
			),
		)
		return Issued(value, sessionId)
	}

	/**
	 * Uses up a refresh token and returns it. A token that comes back after being used may have
	 * been stolen, so all of that user's sessions end. That must be saved even though the request fails.
	 */
	@Transactional(noRollbackFor = [ApiException::class])
	fun consume(value: String): RefreshToken {
		val token = tokens.findByTokenHash(hash(value)) ?: throw invalid()
		val now = Instant.now()
		if (token.expiresAt <= now) throw invalid()
		if (tokens.revoke(token.requireId(), now) == 0) {
			tokens.revokeAll(token.userId, now)
			throw invalid()
		}
		return token
	}

	fun revoke(value: String) {
		tokens.findByTokenHash(hash(value))?.let { tokens.revoke(it.requireId(), Instant.now()) }
	}

	fun revokeAll(userId: UUID) {
		tokens.revokeAll(userId, Instant.now())
	}

	fun revokeOthers(userId: UUID, sessionId: String) {
		tokens.revokeOthers(userId, sessionId, Instant.now())
	}

	fun devices(userId: UUID, currentSessionId: String): List<DeviceResponse> =
		tokens.findByUserIdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(userId, Instant.now()).map {
			val device = it.device
			DeviceResponse(
				it.sessionId, device?.name, device?.platform, device?.osVersion, device?.appVersion,
				it.signedInAt, it.createdAt, current = it.sessionId == currentSessionId,
			)
		}

	fun signOutDevice(userId: UUID, sessionId: String) {
		if (tokens.revokeSession(userId, sessionId, Instant.now()) == 0) throw NotFoundException(ErrorCode.DEVICE_NOT_FOUND)
	}

	class Issued(val value: String, val sessionId: String)

	private fun hash(value: String): String =
		HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.toByteArray()))

	private fun invalid() = UnauthorizedException(ErrorCode.INVALID_REFRESH_TOKEN)
}
