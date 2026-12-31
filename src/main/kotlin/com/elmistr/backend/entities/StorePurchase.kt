package com.elmistr.backend.entities

import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.enums.PlanPeriod
import com.elmistr.backend.enums.StorePurchaseStatus
import com.elmistr.backend.enums.StoreType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

/** What a teacher bought in a store: a season once, or a month that renews by itself. */
@Entity
@Table(name = "store_purchases")
class StorePurchase(
	@Column(nullable = false)
	var teacherId: UUID,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var store: StoreType,
	/** How the store calls it. It stays the same when a month renews. */
	@Column(nullable = false, updatable = false)
	var purchaseKey: String,
	@Column(nullable = false)
	var productId: String,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var plan: PlanCode,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var period: PlanPeriod,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var status: StorePurchaseStatus,
	/** When we last asked the store. */
	@Column(nullable = false)
	var checkedAt: Instant,
) : AuditedEntity() {
	@Column(nullable = false)
	var renews: Boolean = false

	/** Only for a month. */
	var expiresAt: Instant? = null

	@Column(nullable = false)
	var isTest: Boolean = false

	/** Whether we told the store that the teacher got it. */
	@Column(nullable = false)
	var finished: Boolean = false

	/** The plan it started. Null when it is not paid, or could not be started. */
	var teacherPlanId: UUID? = null

	/** It was paid, but an admin has to decide what to do with it. */
	@Column(nullable = false)
	var needsReview: Boolean = false
}
