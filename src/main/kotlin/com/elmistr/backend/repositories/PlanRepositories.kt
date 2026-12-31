package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Plan
import com.elmistr.backend.entities.PlanSettings
import com.elmistr.backend.entities.TeacherPlan
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.time.LocalDate
import java.util.UUID

interface PlanRepository : JpaRepository<Plan, UUID>

interface PlanSettingsRepository : JpaRepository<PlanSettings, UUID>

interface TeacherPlanRepository : JpaRepository<TeacherPlan, UUID> {
	fun findByTeacherIdOrderByIdDesc(teacherId: UUID): List<TeacherPlan>

	/** The latest, which may have ended. */
	fun findFirstByTeacherIdOrderByIdDesc(teacherId: UUID): TeacherPlan?

	@Query("select p from TeacherPlan p where p.teacherId = :teacherId and p.stoppedAt is null and p.startDate <= :today and p.endDate >= :today order by p.id desc limit 1")
	fun findCurrent(teacherId: UUID, today: LocalDate): TeacherPlan?
}
