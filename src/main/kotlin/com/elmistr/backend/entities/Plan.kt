package com.elmistr.backend.entities

import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.enums.PlanPeriod
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

/** What a plan allows and costs now, in EGP. There is one row for each [PlanCode]. */
@Entity
@Table(name = "plans")
class Plan(
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var code: PlanCode,
	/** Null when there is no limit. */
	var maxStudents: Int?,
	@Column(nullable = false)
	var monthlyPrice: Int,
	@Column(nullable = false)
	var seasonPrice: Int,
) : AuditedEntity() {
	fun price(period: PlanPeriod) = if (period == PlanPeriod.MONTH) monthlyPrice else seasonPrice
}
