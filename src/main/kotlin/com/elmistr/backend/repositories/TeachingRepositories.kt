package com.elmistr.backend.repositories

import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.GroupStudent
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.Season
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import java.time.LocalDate
import java.util.UUID

interface SeasonRepository : JpaRepository<Season, UUID> {
	fun findByTeacherIdOrderByStartDateDesc(teacherId: UUID): List<Season>
	fun findByCenterIdOrderByStartDateDesc(centerId: UUID): List<Season>
	fun findByIdAndCenterId(id: UUID, centerId: UUID): Season?

	/** Their own, and those of centers where they teach a group. */
	@Query("select s from Season s where s.teacherId = :teacherId or exists (select 1 from TeachingGroup g where g.season = s and g.teacher.id = :teacherId) order by s.startDate desc, s.id desc")
	fun findOfTeacher(teacherId: UUID): List<Season>

	/**
	 * Those with a group, the latest first. With a [centerId], only with one that meets there, and
	 * with a [teacherId] only with one of that teacher. With [openOn], a teacher's own season must not have ended before it. [search] is in lower case,
	 * and part of the name of the center that owns the season or of a teacher in it. When empty it matches all.
	 */
	@Query(
		"""
		select s from Season s left join s.center owner where (:id is null or s.id = :id) and exists (
		select 1 from TeachingGroup g join g.teacher teacher where g.season = s
		and (:teacherId is null or teacher.id = :teacherId)
		and (:openOn is null or s.teacherId is null or s.endDate >= :openOn)
		and (:centerId is null or g.id in (select there.id from TeachingGroup there where there.center.id = :centerId))
		and (:search = '' or locate(:search, lower(concat(teacher.firstName, ' ', teacher.lastName))) > 0 or locate(:search, lower(owner.name)) > 0))
		order by s.startDate desc, s.id desc
		""",
	)
	fun findWithGroups(id: UUID?, search: String, centerId: UUID?, teacherId: UUID?, openOn: LocalDate?, page: Pageable): Page<Season>
}

interface TeachingGroupRepository : JpaRepository<TeachingGroup, UUID>, JpaSpecificationExecutor<TeachingGroup> {
	@Query("select g from TeachingGroup g where g.id = :id and g.teacher.id = :teacherId")
	fun findOwn(id: UUID, teacherId: UUID): TeachingGroup?

	@Query("select g from TeachingGroup g where g.id = :id and g.season.center.id = :centerId")
	fun findOfCenter(id: UUID, centerId: UUID): TeachingGroup?

	/** Also one in a teacher's own season that meets at the center. */
	@Query("select g from TeachingGroup g where g.id = :id and g.center.id = :centerId")
	fun findAt(id: UUID, centerId: UUID): TeachingGroup?

	/** In all seasons, also those of centers. */
	@Query("select g from TeachingGroup g where g.teacher.id = :teacherId and g.season.endDate >= :start and g.season.startDate <= :end")
	fun findOfTeacherBetween(teacherId: UUID, start: LocalDate, end: LocalDate): List<TeachingGroup>

	/** Only in the teacher's own seasons that have not ended. */
	@Query("select g from TeachingGroup g where g.season.teacherId = :teacherId and g.season.endDate >= :today order by g.season.startDate, g.name, g.id")
	fun findOwnOpen(teacherId: UUID, today: LocalDate): List<TeachingGroup>

	@Query("select distinct g.teacher.id from TeachingGroup g where g.season.id = :seasonId")
	fun findTeacherIds(seasonId: UUID): List<UUID>

	@Query("select g.teacher.id from TeachingGroup g where g.id = :id and g.season.center.id = :centerId")
	fun findTeacherId(id: UUID, centerId: UUID): UUID?
}

interface GroupStudentRepository : JpaRepository<GroupStudent, UUID> {
	@Query("select s from GroupStudent s where s.user.id = :userId order by s.teachingGroup.season.startDate desc, s.id")
	fun findOfUser(userId: UUID): List<GroupStudent>

	@Query("select s from GroupStudent s where s.child.id = :childId order by s.teachingGroup.season.startDate desc, s.id")
	fun findOfChild(childId: UUID): List<GroupStudent>

	@Query("select s from GroupStudent s where s.user.id = :userId and s.teachingGroup.teacher.id = :teacherId and s.teachingGroup.season.endDate >= :today")
	fun findOpenOfUser(userId: UUID, teacherId: UUID, today: LocalDate): List<GroupStudent>

	@Query("select s from GroupStudent s where s.child.id = :childId and s.teachingGroup.teacher.id = :teacherId and s.teachingGroup.season.endDate >= :today")
	fun findOpenOfChild(childId: UUID, teacherId: UUID, today: LocalDate): List<GroupStudent>

	/** Only in seasons that belong to the center. */
	@Query("select s from GroupStudent s where (s.user.id = :studentId or s.child.id = :studentId) and s.teachingGroup.season.center.id = :centerId and s.teachingGroup.season.endDate >= :today")
	fun findOpenOfCenter(studentId: UUID, centerId: UUID, today: LocalDate): List<GroupStudent>
}

interface GroupSlotRepository : JpaRepository<GroupSlot, UUID> {
	/** Those in no group. */
	fun findBySeasonIdAndGroupIdIsNull(seasonId: UUID): List<GroupSlot>

	/** In a season of the teacher's own. */
	@Query("select s from GroupSlot s join fetch s.season season where s.id = :id and season.teacherId = :teacherId")
	fun findOfTeacher(id: UUID, teacherId: UUID): GroupSlot?

	@Query("select s from GroupSlot s where s.id = :id and s.season.center.id = :centerId")
	fun findOfCenter(id: UUID, centerId: UUID): GroupSlot?
}
