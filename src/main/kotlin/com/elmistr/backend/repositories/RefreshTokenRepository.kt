package com.elmistr.backend.repositories

import com.elmistr.backend.entities.RefreshToken
import java.time.Instant
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface RefreshTokenRepository : JpaRepository<RefreshToken, UUID> {
	fun findByTokenHash(tokenHash: String): RefreshToken?

	/** Returns 1 for the one caller that uses the token, 0 if it did not work any more. */
	@Modifying
	@Query("update RefreshToken t set t.revokedAt = :now, t.usedAt = :now where t.id = :id and t.revokedAt is null")
	fun use(id: UUID, now: Instant): Int

	/** Whether the token was used after [since], and nobody has ended the sign-in from then on. */
	@Query(
		"select count(t) > 0 from RefreshToken t where t.id = :id and t.usedAt > :since and not exists " +
			"(select o from RefreshToken o where o.userId = t.userId and o.sessionId = t.sessionId and o.createdAt >= t.createdAt and o.revokedAt is not null and o.usedAt is null)",
	)
	fun wasJustUsed(id: UUID, since: Instant): Boolean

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
