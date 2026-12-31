package com.elmistr.backend.repositories

import com.elmistr.backend.entities.GroupSession
import com.elmistr.backend.entities.SessionStudent
import com.elmistr.backend.enums.Attendance
import com.elmistr.backend.enums.Behavior
import java.time.LocalDate
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query

interface GroupSessionRepository : JpaRepository<GroupSession, UUID>, JpaSpecificationExecutor<GroupSession> {
	@Query("select s from GroupSession s where s.id = :id and s.teachingGroup.teacher.id = :teacherId")
	fun findOwn(id: UUID, teacherId: UUID): GroupSession?

	@Query("select s from GroupSession s where s.id = :id and s.teachingGroup.center.id = :centerId")
	fun findAt(id: UUID, centerId: UUID): GroupSession?

	/** Those of this day, and one that is still running since another day. */
	@Query("select s from GroupSession s where s.teachingGroup.teacher.id = :teacherId and (s.sessionDate = :date or s.endedAt is null)")
	fun findOnDayOrRunning(teacherId: UUID, date: LocalDate): List<GroupSession>

	fun existsByTeachingGroupId(groupId: UUID): Boolean

	/** How many ended sessions each of these groups had, and who came. Groups without one are left out. */
	@Query(
		"""
		select s.teachingGroup.id as groupId, count(distinct s.id) as sessions, count(student.id) as expected,
		sum(case when student.attendance in (PRESENT, LATE) then 1 else 0 end) as came
		from GroupSession s left join s.students student where s.teachingGroup.id in :groupIds and s.endedAt is not null group by s.teachingGroup.id
		""",
	)
	fun countOfGroups(groupIds: Collection<UUID>): List<GroupCount>

	interface GroupCount {
		val groupId: UUID
		val sessions: Long
		val expected: Long
		val came: Long
	}

	@Query("select count(s) > 0 from GroupSession s where s.teachingGroup.season.id = :seasonId and s.sessionDate < :date")
	fun existsBefore(seasonId: UUID, date: LocalDate): Boolean
}

/** [Student sessions][SessionStudent] with a null [teacherId] or [centerId] are those of all teachers or places. */
interface SessionStudentRepository : JpaRepository<SessionStudent, UUID> {
	@Query("select s from SessionStudent s $OF_STUDENT order by s.session.sessionDate desc, s.session.startMinute desc, s.id")
	fun findOfStudent(studentId: UUID, teacherId: UUID?, centerId: UUID?, page: Pageable): Page<SessionStudent>

	@Query("select s.attendance as attendance, count(s) as total from SessionStudent s $OF_STUDENT group by s.attendance")
	fun countOfStudent(studentId: UUID, teacherId: UUID?, centerId: UUID?): List<AttendanceCount>

	/** With [sentOnly], only of sessions whose report was sent. */
	@Query(
		"select s.behavior as behavior, count(s) as total, count(s.mark) as marks, sum(s.mark) as points from SessionStudent s " +
			"$OF_STUDENT and (:sentOnly = false or s.session.reportSentAt is not null) group by s.behavior",
	)
	fun countResultsOfStudent(studentId: UUID, teacherId: UUID?, centerId: UUID?, sentOnly: Boolean): List<ResultCount>

	/** Of the ended sessions with a teacher in a season, from the first. Those without attendance are left out. */
	@Query(
		"""
		select s.session.sessionDate as date, s.attendance as attendance from SessionStudent s where s.session.endedAt is not null and s.attendance is not null
		and s.session.teachingGroup.teacher.id = :teacherId and s.session.teachingGroup.season.id = :seasonId
		and (s.childId = :studentId or s.userId = :studentId) order by s.session.sessionDate, s.id
		""",
	)
	fun findHeld(teacherId: UUID, seasonId: UUID, studentId: UUID): List<HeldSession>

	interface HeldSession {
		val date: LocalDate
		val attendance: Attendance
	}

	interface ResultCount {
		val behavior: Behavior?
		val total: Long
		val marks: Long

		/** Null when there are no marks. */
		val points: Long?
	}

	/** Of each student in the ended sessions with a teacher in a season, also those in another group than now. */
	@Query(
		"""
		select s.childId as childId, s.userId as userId, count(s) as expected, sum(case when s.attendance in (PRESENT, LATE) then 1 else 0 end) as came,
		avg(s.mark) as quizAverage from SessionStudent s join s.session session join session.teachingGroup teachingGroup
		where session.deletedAt is null and session.endedAt is not null and teachingGroup.season.id = :seasonId and teachingGroup.teacher.id = :teacherId
		and (:centerId is null or teachingGroup.id in $AT_CENTER) group by s.childId, s.userId
		""",
	)
	fun countInSeason(seasonId: UUID, teacherId: UUID, centerId: UUID?): List<StudentCount>

	interface StudentCount {
		/** Either this or [userId]. */
		val childId: UUID?
		val userId: UUID?
		val expected: Long
		val came: Long
		val quizAverage: Double?
	}

	interface AttendanceCount {
		val attendance: Attendance?
		val total: Long
	}

	private companion object {
		/** On its own, because `teachingGroup.center.id` would leave out every group without a center. */
		const val AT_CENTER = "(select g.id from TeachingGroup g where g.center.id = :centerId)"
		const val OF_STUDENT = """
			where (s.childId = :studentId or s.userId = :studentId) and s.session.deletedAt is null
			and (:teacherId is null or s.session.teachingGroup.teacher.id = :teacherId)
			and (:centerId is null or s.session.teachingGroup.id in $AT_CENTER)
		"""
	}
}
