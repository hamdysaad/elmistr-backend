package com.elmistr.backend.repositories

import com.elmistr.backend.entities.PaymentGateway
import com.elmistr.backend.enums.PaymentGatewayType
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

interface PaymentGatewayRepository : JpaRepository<PaymentGateway, UUID> {
	fun findAllByOrderBySortOrderAscIdAsc(): List<PaymentGateway>
	fun findByType(type: PaymentGatewayType): PaymentGateway?

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select g from PaymentGateway g order by g.id")
	fun findAllLocked(): List<PaymentGateway>

	// Queries, so that a payment does not count as someone changing the gateway.
	@Transactional
	@Modifying
	@Query("update PaymentGateway g set g.lastUsedAt = :now where g.id = :id")
	fun recordUsed(id: UUID, now: Instant): Int

	@Transactional
	@Modifying
	@Query("update PaymentGateway g set g.lastFailedAt = :now, g.lastError = :error where g.id = :id")
	fun recordFailed(id: UUID, now: Instant, error: String): Int
}
