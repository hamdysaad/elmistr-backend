package com.elmistr.backend.repositories

import com.elmistr.backend.entities.GroupStudent
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.TeachingSession
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.time.LocalDate
import java.util.UUID

interface TeachingSessionRepository : JpaRepository<TeachingSession, UUID> {
	fun findByTeacherIdOrderByStartDateDesc(teacherId: UUID): List<TeachingSession>
	fun findByIdAndTeacherId(id: UUID, teacherId: UUID): TeachingSession?
}

interface TeachingGroupRepository : JpaRepository<TeachingGroup, UUID> {
	@Query("select g from TeachingGroup g where g.id = :id and g.session.teacherId = :teacherId")
	fun findOwn(id: UUID, teacherId: UUID): TeachingGroup?
}

interface GroupStudentRepository : JpaRepository<GroupStudent, UUID> {
	@Query("select s from GroupStudent s where s.user.id = :userId order by s.teachingGroup.session.startDate desc, s.id")
	fun findOfUser(userId: UUID): List<GroupStudent>

	@Query("select s from GroupStudent s where s.child.id = :childId order by s.teachingGroup.session.startDate desc, s.id")
	fun findOfChild(childId: UUID): List<GroupStudent>

	@Query("select s from GroupStudent s where s.user.id = :userId and s.teachingGroup.session.teacherId = :teacherId and s.teachingGroup.session.endDate >= :today")
	fun findOpenOfUser(userId: UUID, teacherId: UUID, today: LocalDate): List<GroupStudent>

	@Query("select s from GroupStudent s where s.child.id = :childId and s.teachingGroup.session.teacherId = :teacherId and s.teachingGroup.session.endDate >= :today")
	fun findOpenOfChild(childId: UUID, teacherId: UUID, today: LocalDate): List<GroupStudent>
}
