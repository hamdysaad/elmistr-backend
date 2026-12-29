package com.elmistr.backend.repositories

import com.elmistr.backend.entities.GroupStudent
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.TeachingSession
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.time.LocalDate

interface TeachingSessionRepository : JpaRepository<TeachingSession, Long> {
	fun findByTeacherIdOrderByStartDateDesc(teacherId: Long): List<TeachingSession>
	fun findByIdAndTeacherId(id: Long, teacherId: Long): TeachingSession?
}

interface TeachingGroupRepository : JpaRepository<TeachingGroup, Long> {
	@Query("select g from TeachingGroup g where g.id = :id and g.session.teacherId = :teacherId")
	fun findOwn(id: Long, teacherId: Long): TeachingGroup?
}

interface GroupStudentRepository : JpaRepository<GroupStudent, Long> {
	@Query("select s from GroupStudent s where s.user.id = :userId order by s.teachingGroup.session.startDate desc, s.id")
	fun findOfUser(userId: Long): List<GroupStudent>

	@Query("select s from GroupStudent s where s.child.id = :childId order by s.teachingGroup.session.startDate desc, s.id")
	fun findOfChild(childId: Long): List<GroupStudent>

	@Query("select s from GroupStudent s where s.user.id = :userId and s.teachingGroup.session.teacherId = :teacherId and s.teachingGroup.session.endDate >= :today")
	fun findOpenOfUser(userId: Long, teacherId: Long, today: LocalDate): List<GroupStudent>

	@Query("select s from GroupStudent s where s.child.id = :childId and s.teachingGroup.session.teacherId = :teacherId and s.teachingGroup.session.endDate >= :today")
	fun findOpenOfChild(childId: Long, teacherId: Long, today: LocalDate): List<GroupStudent>
}
