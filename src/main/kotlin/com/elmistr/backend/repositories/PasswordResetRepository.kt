package com.elmistr.backend.repositories

import com.elmistr.backend.entities.PasswordReset
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.Instant

interface PasswordResetRepository : JpaRepository<PasswordReset, Long> {
	fun findFirstByUserIdOrderByIdDesc(userId: Long): PasswordReset?
	fun countByUserIdAndCreatedAtAfter(userId: Long, since: Instant): Long
	fun findByTokenHash(tokenHash: String): PasswordReset?

	/** Counts a guess before it is checked, so parallel requests cannot get extra ones. Returns 0 when none are left. */
	@Modifying
	@Query("update PasswordReset r set r.attempts = r.attempts + 1 where r.id = :id and r.attempts < :max and r.verifiedAt is null")
	fun countAttempt(id: Long, max: Int): Int

	/** Returns 1 for the one caller that exchanges the code for a token. */
	@Modifying
	@Query("update PasswordReset r set r.verifiedAt = :now, r.tokenHash = :tokenHash, r.expiresAt = :expiresAt where r.id = :id and r.verifiedAt is null")
	fun markVerified(id: Long, now: Instant, tokenHash: String, expiresAt: Instant): Int

	/** Returns 1 for the one caller that uses the token. */
	@Modifying
	@Query("update PasswordReset r set r.usedAt = :now where r.id = :id and r.usedAt is null")
	fun markUsed(id: Long, now: Instant): Int
}
