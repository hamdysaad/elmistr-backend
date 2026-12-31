package com.elmistr.backend.repositories

import com.elmistr.backend.entities.PlanPayment
import com.elmistr.backend.entities.StoreAccount
import com.elmistr.backend.entities.StorePurchase
import com.elmistr.backend.enums.StoreType
import java.time.Instant
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.transaction.annotation.Transactional

interface StoreAccountRepository : JpaRepository<StoreAccount, UUID> {
	fun findByType(type: StoreType): StoreAccount?

	// Queries, so that a purchase does not count as someone changing the account.
	@Transactional
	@Modifying
	@Query("update StoreAccount a set a.lastUsedAt = :now where a.id = :id")
	fun recordUsed(id: UUID, now: Instant): Int

	@Transactional
	@Modifying
	@Query("update StoreAccount a set a.lastFailedAt = :now, a.lastError = :error where a.id = :id")
	fun recordFailed(id: UUID, now: Instant, error: String): Int
}

interface StorePurchaseRepository : JpaRepository<StorePurchase, UUID>, JpaSpecificationExecutor<StorePurchase> {
	fun findByStoreAndPurchaseKey(store: StoreType, purchaseKey: String): StorePurchase?
	fun findByTeacherPlanIdIn(teacherPlanIds: Collection<UUID>): List<StorePurchase>

	@Query("select count(p) > 0 from StorePurchase p where p.teacherId = :teacherId and p.renews = true and p.status = PAID")
	fun hasRenewing(teacherId: UUID): Boolean

	/** Those about which the store may have more to say, if a notification was lost. */
	@Query(
		"""select p.id from StorePurchase p where p.checkedAt < :before and p.createdAt > :oldest
		and (p.status = WAITING or (p.status = PAID and ((p.period = MONTH and p.expiresAt < :now) or (p.finished = false and p.teacherPlanId is not null))))
		order by p.checkedAt""",
	)
	fun findToCheck(before: Instant, oldest: Instant, now: Instant, page: Pageable): List<UUID>
}

interface PlanPaymentRepository : JpaRepository<PlanPayment, UUID> {
	fun findByStoreAndOrderId(store: StoreType, orderId: String): PlanPayment?
	fun findByPurchaseIdInOrderByPaidAtDesc(purchaseIds: Collection<UUID>): List<PlanPayment>
	fun findByTeacherPlanIdIn(teacherPlanIds: Collection<UUID>): List<PlanPayment>
	fun findByTeacherId(teacherId: UUID, page: Pageable): Page<PlanPayment>
}
