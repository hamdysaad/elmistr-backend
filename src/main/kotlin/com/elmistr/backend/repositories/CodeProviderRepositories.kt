package com.elmistr.backend.repositories

import com.elmistr.backend.entities.CodeChannelOrder
import com.elmistr.backend.entities.CodeProvider
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

interface CodeProviderRepository : JpaRepository<CodeProvider, UUID> {
	fun findAllByOrderBySortOrderAscIdAsc(): List<CodeProvider>
	fun findByActiveTrueOrderBySortOrderAscIdAsc(): List<CodeProvider>

	// Queries, so that sending a code does not count as someone changing the provider.
	@Transactional
	@Modifying
	@Query("update CodeProvider p set p.lastSentAt = :now where p.id = :id")
	fun recordSent(id: UUID, now: Instant): Int

	@Transactional
	@Modifying
	@Query("update CodeProvider p set p.lastFailedAt = :now, p.lastError = :error where p.id = :id")
	fun recordFailed(id: UUID, now: Instant, error: String): Int
}

interface CodeChannelRepository : JpaRepository<CodeChannelOrder, UUID> {
	fun findAllByOrderBySortOrder(): List<CodeChannelOrder>

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from CodeChannelOrder c order by c.id")
	fun findAllLocked(): List<CodeChannelOrder>
}
