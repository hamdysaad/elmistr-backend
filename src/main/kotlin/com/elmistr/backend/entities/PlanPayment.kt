package com.elmistr.backend.entities

import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.enums.PlanPeriod
import com.elmistr.backend.enums.StoreType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

/** One time that a teacher paid for a plan: a store took the money, or an admin received it in cash. [createdBy] is then that admin. */
@Entity
@Table(name = "plan_payments")
class PlanPayment(
	/** This, [store] and [orderId] are null for cash. */
	@Column(updatable = false)
	var purchaseId: UUID?,
	@Column(nullable = false, updatable = false)
	var teacherId: UUID,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(updatable = false)
	var store: StoreType?,
	@Column(updatable = false)
	var orderId: String?,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var plan: PlanCode,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var period: PlanPeriod,
	/** Null when the store does not tell. */
	@Column(updatable = false)
	var amount: BigDecimal?,
	@Column(updatable = false)
	var currency: String?,
	@Column(nullable = false, updatable = false)
	var paidAt: Instant,
	/** Only for cash. A purchase in a store has its own. */
	@Column(updatable = false)
	var teacherPlanId: UUID? = null,
) : AuditedEntity() {
	var refundedAt: Instant? = null
}
