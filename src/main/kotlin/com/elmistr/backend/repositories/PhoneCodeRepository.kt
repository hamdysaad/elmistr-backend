package com.elmistr.backend.repositories

import com.elmistr.backend.entities.PhoneCode
import com.elmistr.backend.enums.CodePurpose
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

interface PhoneCodeRepository : JpaRepository<PhoneCode, UUID> {
	fun findFirstByPhoneAndPurposeOrderByIdDesc(phone: String, purpose: CodePurpose): PhoneCode?
	fun countByPhoneAndCreatedAtAfter(phone: String, since: Instant): Long

	/** Counts a guess before it is checked, so parallel requests cannot get extra ones. Returns 0 when none are left. */
	@Modifying
	@Query("update PhoneCode c set c.attempts = c.attempts + 1 where c.id = :id and c.attempts < :max and c.usedAt is null")
	fun countAttempt(id: UUID, max: Int): Int

	/** Returns 1 for the one caller that uses the code. */
	@Modifying
	@Query("update PhoneCode c set c.usedAt = :now where c.id = :id and c.usedAt is null")
	fun markUsed(id: UUID, now: Instant): Int

	@Transactional
	@Modifying
	@Query("update PhoneCode c set c.emailed = true where c.id = :id")
	fun markEmailed(id: UUID): Int
}
