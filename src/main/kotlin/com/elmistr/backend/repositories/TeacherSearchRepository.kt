package com.elmistr.backend.repositories

import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.enums.UserStatus
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Somewhere a teacher teaches, with a price. The [lat] and [lng] are the real ones. */
data class TeachingPoint(
	val teacherId: UUID, val place: TeachingPlace, val centerId: UUID?, val centerName: String?, val lat: Double?, val lng: Double?, val maxDistanceKm: Int?, val price: Int,
)

/** A day on which a group has a seat. */
data class DayWithSeat(val teacherId: UUID, val place: TeachingPlace, val centerId: UUID?, val day: DayOfWeek)

/** Somewhere on the map, whatever it costs. */
data class TeacherPoint(val teacherId: UUID, val place: TeachingPlace, val centerId: UUID?, val centerName: String?, val lat: Double, val lng: Double, val maxDistanceKm: Int?)

data class TeacherSubject(val teacherId: UUID, val subject: String)

data class FreeDay(val teacherId: UUID, val day: DayOfWeek)

/**
 * What parents, and at the end admins, find teachers with. For parents only active teachers who take new students, and never the [userId] who asks.
 * What is null is not looked at. Without a grade there is a row for each price.
 */
interface TeacherSearchRepository : Repository<User, UUID> {
	@Query(
		"""
		select new com.elmistr.backend.repositories.TeachingPoint(u.id, price.place, c.id, c.name, c.lat, c.lng, null, price.oneSession)
		from User u join u.teachingPlaces p join u.centers c join TeacherPrice price on price.userId = u.id and price.place = p.place
		where p.place = CENTER and c.active = true and c.lat between :south and :north and c.lng between :west and :east and $FOUND
		""",
	)
	fun findAtCenters(userId: UUID, subject: String?, grade: String?, maxPrice: Int?, south: Double, north: Double, west: Double, east: Double): List<TeachingPoint>

	@Query(
		"""
		select new com.elmistr.backend.repositories.TeachingPoint(u.id, price.place, null, null, p.lat, p.lng, p.maxDistanceKm, price.oneSession)
		from User u join u.teachingPlaces p join TeacherPrice price on price.userId = u.id and price.place = p.place
		where p.place = :place and p.lat between :south and :north and p.lng between :west and :east and $FOUND
		""",
	)
	fun findAtHomes(place: TeachingPlace, userId: UUID, subject: String?, grade: String?, maxPrice: Int?, south: Double, north: Double, west: Double, east: Double): List<TeachingPoint>

	/** Places that are nowhere on the map, such as online. */
	@Query(
		"""
		select new com.elmistr.backend.repositories.TeachingPoint(u.id, price.place, null, null, null, null, null, price.oneSession)
		from User u join u.teachingPlaces p join TeacherPrice price on price.userId = u.id and price.place = p.place
		where p.place = OTHER and $FOUND
		""",
	)
	fun findElsewhere(userId: UUID, subject: String?, grade: String?, maxPrice: Int?): List<TeachingPoint>

	/** Of slots without a group. Like the one below, only in the teacher's own seasons, which are those that parents can book. */
	@Query(
		"""
		select distinct new com.elmistr.backend.repositories.FreeDay(season.teacherId, s.weekday) from GroupSlot s join s.season season
		where season.teacherId in :teacherIds and season.endDate > :today and s.groupId is null and (s.onlyOn is null or s.onlyOn > :today)
		""",
	)
	fun findFreeDays(teacherIds: Collection<UUID>, today: LocalDate): List<FreeDay>

	/** Seats that are offered to other parents are taken. */
	@Query(
		"""
		select distinct new com.elmistr.backend.repositories.DayWithSeat(season.teacherId, g.place, c.id, s.weekday)
		from TeachingGroup g join g.season season join g.slots s left join g.center c
		where season.teacherId in :teacherIds and season.endDate > :today and (s.onlyOn is null or s.onlyOn > :today) and (:grade is null or g.grade = :grade)
		and g.seats > (select count(st) from GroupStudent st where st.teachingGroup = g) + (select count(b) from Booking b where b.groupId = g.id and b.status = OFFERED and b.answerBy > :now)
		""",
	)
	fun findDaysWithSeats(teacherIds: Collection<UUID>, grade: String?, today: LocalDate, now: Instant): List<DayWithSeat>

	/** For admins: all teachers, also those whom parents cannot find. [search] is in lower case, and matches everyone when empty. */
	@Query(
		"""
		select u from User u where exists (select 1 from u.roles r where r.name = TEACHER)
		and (:status is null or u.status = :status)
		and (:search = '' or locate(:search, lower(concat(u.firstName, ' ', u.lastName))) > 0)
		and (:subject is null or :subject member of u.subjects) and (:grade is null or :grade member of u.grades)
		order by u.firstName, u.lastName, u.id
		""",
	)
	fun findTeachers(search: String, status: UserStatus?, subject: String?, grade: String?): List<User>

	@Query(
		"""
		select new com.elmistr.backend.repositories.TeacherPoint(u.id, p.place, c.id, c.name, c.lat, c.lng, null)
		from User u join u.teachingPlaces p join u.centers c where p.place = CENTER and c.lat is not null and c.lng is not null and u.id in :teacherIds
		order by c.name, c.id
		""",
	)
	fun findCenterPoints(teacherIds: Collection<UUID>): List<TeacherPoint>

	@Query(
		"""
		select new com.elmistr.backend.repositories.TeacherPoint(u.id, p.place, null, null, p.lat, p.lng, p.maxDistanceKm)
		from User u join u.teachingPlaces p where p.lat is not null and p.lng is not null and u.id in :teacherIds order by p.place
		""",
	)
	fun findHomePoints(teacherIds: Collection<UUID>): List<TeacherPoint>

	@Query("select new com.elmistr.backend.repositories.TeacherSubject(u.id, s) from User u join u.subjects s where u.id in :teacherIds order by s")
	fun findSubjects(teacherIds: Collection<UUID>): List<TeacherSubject>

	private companion object {
		const val FOUND = """u.status = ACTIVE and u.takingNewStudents = true and u.id <> :userId
			and exists (select 1 from u.roles r where r.name = TEACHER)
			and (:subject is null or :subject member of u.subjects)
			and (:grade is null or price.grade = :grade)
			and (:maxPrice is null or price.oneSession <= :maxPrice)"""
	}
}
