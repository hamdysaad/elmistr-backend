package com.elmistr.backend.repositories

import com.elmistr.backend.entities.RefreshToken
import java.time.Instant
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface RefreshTokenRepository : JpaRepository<RefreshToken, UUID> {
	fun findByTokenHash(tokenHash: String): RefreshToken?

	/** Returns 1 for the one caller that revokes the token, 0 if it was already revoked. */
	@Modifying
	@Query("update RefreshToken t set t.revokedAt = :now where t.id = :id and t.revokedAt is null")
	fun revoke(id: UUID, now: Instant): Int

	@Modifying
	@Query("update RefreshToken t set t.revokedAt = :now where t.userId = :userId and t.revokedAt is null")
	fun revokeAll(userId: UUID, now: Instant): Int

	@Modifying
	@Query("update RefreshToken t set t.revokedAt = :now where t.userId = :userId and t.sessionId = :sessionId and t.revokedAt is null")
	fun revokeSession(userId: UUID, sessionId: String, now: Instant): Int

	@Modifying
	@Query("update RefreshToken t set t.revokedAt = :now where t.userId = :userId and t.sessionId <> :sessionId and t.revokedAt is null")
	fun revokeOthers(userId: UUID, sessionId: String, now: Instant): Int

	/** The live token of each signed-in device. */
	fun findByUserIdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(userId: UUID, now: Instant): List<RefreshToken>
}
