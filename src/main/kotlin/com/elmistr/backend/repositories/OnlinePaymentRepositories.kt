package com.elmistr.backend.repositories

import com.elmistr.backend.entities.OnlinePayment
import com.elmistr.backend.entities.PayoutAccount
import com.elmistr.backend.enums.PaymentGatewayType
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query

interface OnlinePaymentRepository : JpaRepository<OnlinePayment, UUID>, JpaSpecificationExecutor<OnlinePayment> {
	fun findByGatewayAndOrderId(gateway: PaymentGatewayType, orderId: String): OnlinePayment?
	fun findByPaymentIdOrderByIdDesc(paymentId: UUID): List<OnlinePayment>

	/** Those that arrived and were used. */
	@Query("select o from OnlinePayment o where o.payment.id in :paymentIds and o.status = PAID and o.needsReview = false")
	fun findPaid(paymentIds: Collection<UUID>): List<OnlinePayment>

	@Query("select o.teacher.id from OnlinePayment o where o.id = :id")
	fun findTeacherId(id: UUID): UUID?
}

interface PayoutAccountRepository : JpaRepository<PayoutAccount, UUID>, JpaSpecificationExecutor<PayoutAccount> {
	fun findByTeacherId(teacherId: UUID): PayoutAccount?
}
