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
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** A plan that a teacher has or had. On a day without one they are on [PlanCode.FREE]. */
@Entity
@Table(name = "teacher_plans")
class TeacherPlan(
	@Column(nullable = false, updatable = false)
	var teacherId: UUID,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var plan: PlanCode,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var period: PlanPeriod,
	/** That of the day it was given, in EGP. */
	@Column(nullable = false, updatable = false)
	var price: Int,
	@Column(nullable = false, updatable = false)
	var startDate: LocalDate,
	/** The last day. It moves when a month from a store renews. */
	@Column(nullable = false)
	var endDate: LocalDate,
) : AuditedEntity() {
	/** When it was ended early, or replaced by another. */
	var stoppedAt: Instant? = null

	/** The last day on which the teacher really had it. */
	val lastDay: LocalDate get() = stoppedAt?.let { minOf(Season.dayOf(it), endDate) } ?: endDate
}
