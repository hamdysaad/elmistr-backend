package com.elmistr.backend.services

import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.TeacherFileKind
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.SeasonRepository
import com.elmistr.backend.repositories.TeacherFileRepository
import com.elmistr.backend.repositories.TeacherPriceRepository
import com.elmistr.backend.repositories.TeacherSearchRepository
import com.elmistr.backend.repositories.TeachingPoint
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.responses.FoundPlaceResponse
import com.elmistr.backend.responses.FoundTeacherResponse
import com.elmistr.backend.responses.GroupCenter
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PublicPlaceResponse
import com.elmistr.backend.responses.PublicTeacherResponse
import com.elmistr.backend.responses.PublicTimeResponse
import com.elmistr.backend.responses.TeacherLocationResponse
import com.elmistr.backend.responses.TeacherPointResponse
import com.elmistr.backend.responses.toGroupCenter
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.services.files.FileContent
import com.elmistr.backend.services.files.FileStorage
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.DayOfWeek
import java.time.Instant
import java.util.UUID
import kotlin.math.round

/** What to look for. What is null is not looked at, but without a [place] only those on the map are found. */
data class TeacherSearchFilter(
	val childId: UUID?, val subject: String?, val place: TeachingPlace?, val distanceKm: Int, val maxPrice: Int?, val days: Set<DayOfWeek>,
)

/** Parents find teachers near them, and see what a teacher tells everyone. Where a teacher lives is only shown roughly. */
@Service
class TeacherSearchService(
	private val search: TeacherSearchRepository,
	private val users: UserRepository,
	private val children: ChildRepository,
	private val prices: TeacherPriceRepository,
	private val seasons: SeasonRepository,
	private val files: TeacherFileRepository,
	private val storage: FileStorage,
	private val slots: SlotService,
	private val groupService: TeachingGroupService,
	private val bookings: BookingListService,
	private val gradeService: GradeService,
) : BaseService() {

	/** The nearest first. */
	@Transactional(readOnly = true)
	fun find(userId: UUID, lat: Double?, lng: Double?, filter: TeacherSearchFilter, page: Int, size: Int): PageResponse<FoundTeacherResponse> {
		if (page < 0 || size !in 1..100) throw BadRequestException(ErrorCode.INVALID_PAGE)
		val from = location(lat, lng) ?: throw BadRequestException(ErrorCode.INVALID_LOCATION)
		if (filter.distanceKm !in 1..MAX_KM) throw BadRequestException(ErrorCode.INVALID_PARAMETER)
		val grade = grade(userId, filter.childId)
		var found = points(userId, from, grade, filter)
			.mapNotNull { point -> point.seenFrom(from, filter.distanceKm)?.let { point.teacherId to it } }
			.groupBy({ it.first }, { it.second })
			.mapValues { (_, places) -> cheapest(places) }
		if (filter.days.isNotEmpty()) {
			val days = freeDays(found, grade)
			found = found.filterKeys { id -> days[id].orEmpty().any { it in filter.days } }
		}
		val order = compareBy<Map.Entry<UUID, List<FoundPlaceResponse>>>({ it.value.first().distanceKm }, { it.value.first().price }, { it.key })
		val shown = found.entries.sortedWith(order).drop((page.toLong() * size).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()).take(size).associate { it.key to it.value }
		return PageResponse(respond(shown, grade), page, size, found.size.toLong(), (found.size + size - 1) / size)
	}

	/** Also of a teacher who takes no new students, because the current ones can still open it. */
	@Transactional(readOnly = true)
	fun get(userId: UUID, teacherId: UUID, childId: UUID?, lat: Double?, lng: Double?): PublicTeacherResponse {
		val from = location(lat, lng)
		val teacher = users.findByIdOrNull(teacherId)?.takeIf { it.id != userId && it.isActiveTeacher }.orNotFound(ErrorCode.USER_NOT_FOUND)
		val grade = grade(userId, childId)
		val checked = files.findByUserIdOrderById(teacherId).filter { it.checkedAt != null }
		val kinds = checked.map { it.kind }
		val open = seasons.findByTeacherIdOrderByStartDateDesc(teacherId).filter { it.endDate > Season.today() }
		return PublicTeacherResponse(
			teacherId, teacher.fullName, checked.find { it.kind == TeacherFileKind.PHOTO }?.requireId(), teacher.about, teacher.yearsOfExperience,
			teacher.subjects.sorted(), sorted(teacher.grades), kinds.containsAll(ID), TeacherFileKind.CERTIFICATE in kinds, teacher.takingNewStudents,
			places(teacher, grade, from, open), times(open, grade),
		)
	}

	/** Only one that an admin checked, of an active teacher. */
	fun photo(teacherId: UUID): FileContent =
		files.findPublicPhoto(teacherId).orNotFound(ErrorCode.FILE_NOT_FOUND).let { FileContent(it.contentType, storage.read(it.storageKey)) }

	/** For admins: every teacher, with the real points. All at once, because a map has no pages. */
	@Transactional(readOnly = true)
	fun locations(search: String?, status: UserStatus?, subject: String?, grade: String?): List<TeacherLocationResponse> {
		val teachers = this.search.findTeachers(search.orEmpty().trim().lowercase(), status, subject, grade)
		if (teachers.isEmpty()) return emptyList()
		val ids = teachers.map { it.requireId() }
		val subjects = this.search.findSubjects(ids).groupBy({ it.teacherId }, { it.subject })
		val points = (this.search.findCenterPoints(ids) + this.search.findHomePoints(ids)).groupBy { it.teacherId }
		return teachers.map { teacher ->
			val id = teacher.requireId()
			TeacherLocationResponse(
				id, teacher.fullName, teacher.status, teacher.takingNewStudents, subjects[id].orEmpty(),
				points[id].orEmpty().map { TeacherPointResponse(it.place, it.centerId?.let { center -> GroupCenter(center, checkNotNull(it.centerName)) }, it.lat, it.lng, it.maxDistanceKm) },
			)
		}
	}

	private fun points(userId: UUID, from: Location, grade: String?, filter: TeacherSearchFilter): List<TeachingPoint> {
		val (min, max) = from.around(filter.distanceKm)
		fun homes(place: TeachingPlace) = search.findAtHomes(place, userId, filter.subject, grade, filter.maxPrice, min.lat, max.lat, min.lng, max.lng)
		return (filter.place?.let(::listOf) ?: ON_THE_MAP).flatMap {
			when (it) {
				TeachingPlace.CENTER -> search.findAtCenters(userId, filter.subject, grade, filter.maxPrice, min.lat, max.lat, min.lng, max.lng)
				TeachingPlace.OTHER -> search.findElsewhere(userId, filter.subject, grade, filter.maxPrice)
				else -> homes(it)
			}
		}
	}

	/** Null when it is further than [km], or than the teacher travels. */
	private fun TeachingPoint.seenFrom(from: Location, km: Int): FoundPlaceResponse? {
		val center = centerId?.let { GroupCenter(it, checkNotNull(centerName)) }
		if (place == TeachingPlace.OTHER) return FoundPlaceResponse(place, null, null, null, null, false, price)
		val shown = Location(checkNotNull(lat), checkNotNull(lng)).let { if (place.isHome) it.approximate() else it }
		val distance = from.kmTo(shown)
		if (distance > minOf(km, maxDistanceKm ?: km)) return null
		return FoundPlaceResponse(place, center, rounded(distance), shown.lat, shown.lng, place.isHome, price)
	}

	/** One for each place: without a grade there is one for each price. */
	private fun cheapest(places: List<FoundPlaceResponse>): List<FoundPlaceResponse> =
		places.groupBy { it.place to it.center?.id }.values.map { same -> same.minBy { it.price } }.sortedWith(compareBy({ it.distanceKm }, { it.price }))

	/** Free times can be at any place, and seats only where the group meets. */
	private fun freeDays(found: Map<UUID, List<FoundPlaceResponse>>, grade: String?): Map<UUID, Set<DayOfWeek>> {
		if (found.isEmpty()) return emptyMap()
		val seats = search.findDaysWithSeats(found.keys, grade, Season.today(), Instant.now())
			.filter { seat -> found.getValue(seat.teacherId).any { it.place == seat.place && it.center?.id == seat.centerId } }
		return (search.findFreeDays(found.keys, Season.today()).map { it.teacherId to it.day } + seats.map { it.teacherId to it.day })
			.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
	}

	private fun respond(found: Map<UUID, List<FoundPlaceResponse>>, grade: String?): List<FoundTeacherResponse> {
		if (found.isEmpty()) return emptyList()
		val teachers = users.findAllById(found.keys).associateBy { it.requireId() }
		val photos = files.findByUserIdInAndKindAndCheckedAtIsNotNull(found.keys, TeacherFileKind.PHOTO).associate { it.userId to it.requireId() }
		val days = freeDays(found, grade)
		return found.map { (id, places) ->
			val teacher = teachers.getValue(id)
			FoundTeacherResponse(
				id, teacher.fullName, photos[id], teacher.subjects.sorted(), sorted(teacher.grades), teacher.yearsOfExperience,
				days[id].orEmpty().sortedBy { it.plus(2).value }, places,
			)
		}
	}

	private fun places(teacher: User, grade: String?, from: Location?, open: List<Season>): List<PublicPlaceResponse> {
		val positions = gradeService.positions()
		val offered = prices.findByUserId(teacher.requireId()).filter { groupService.fits(grade, it.grade) }.sortedBy { positions[it.grade] }
		val groups = open.flatMap { it.groups }.filter { groupService.fits(grade, it.grade) }
		return teacher.teachingPlaces.sortedBy { it.place }.flatMap { place ->
			val kind = place.place
			val at = offered.filter { it.place == kind }.map { it.toResponse() }
			fun respond(center: GroupCenter?, address: String?, lat: Double?, lng: Double?): PublicPlaceResponse {
				val point = if (lat == null || lng == null) null else Location(lat, lng).let { if (kind.isHome) it.approximate() else it }
				return PublicPlaceResponse(
					kind, center, address, if (from == null || point == null) null else rounded(from.kmTo(point)), point?.lat, point?.lng, kind.isHome, place.maxDistanceKm,
					groups.filter { it.place == kind && it.center?.id == center?.id }.maxOfOrNull { it.seats }, at,
				)
			}
			when (kind) {
				TeachingPlace.CENTER -> teacher.centers.filter { it.active }.sortedBy { it.name }.map { respond(it.toGroupCenter(), it.address, it.lat, it.lng) }
				TeachingPlace.OTHER -> listOf(respond(null, place.address, null, null))
				else -> listOf(respond(null, null, place.lat, place.lng))
			}
		}.sortedWith(compareBy(nullsLast()) { it.distanceKm })
	}

	/** A time that is in two seasons is there once, and is free when it is in one of them. */
	private fun times(open: List<Season>, grade: String?): List<PublicTimeResponse> {
		val all: List<Pair<GroupSlot, Boolean>> = open.flatMap { season ->
			slots.free(season).map { it to true } + season.groups.flatMap { group ->
				val free = groupService.fits(grade, group.grade) && bookings.seatsLeft(group) > 0
				group.slots.map { it to free }
			}
		}
		return all.filter { (slot) -> slot.isAhead() }.groupBy({ (slot) -> slot.toResponse().copy(id = NO_ID) }, { it.second })
			.map { (slot, free) -> PublicTimeResponse(slot.day, slot.date, slot.startTime, slot.minutes, free.any { it }) }
			.sortedWith(compareBy({ it.day.plus(2).value }, { it.startTime }, { it.date }))
	}

	/** Null when neither was sent. */
	private fun location(lat: Double?, lng: Double?): Location? {
		if (lat == null && lng == null) return null
		return Location(lat ?: throw BadRequestException(ErrorCode.INVALID_LOCATION), lng ?: throw BadRequestException(ErrorCode.INVALID_LOCATION))
			.also { if (!it.isValid) throw BadRequestException(ErrorCode.INVALID_LOCATION) }
	}

	/** Of the child, or mine. Null when I have not said what I study. */
	private fun grade(userId: UUID, childId: UUID?): String? =
		if (childId == null) users.findByIdOrNull(userId).orNotFound(ErrorCode.USER_NOT_FOUND).grade
		else children.findByIdAndUserId(childId, userId).orNotFound(ErrorCode.CHILD_NOT_FOUND).grade

	private fun sorted(grades: Set<String>): List<String> = gradeService.positions().let { positions -> grades.sortedBy { positions[it] } }

	private fun rounded(km: Double) = round(km * 10) / 10

	private companion object {
		const val MAX_KM = 100
		val ON_THE_MAP = TeachingPlace.entries - TeachingPlace.OTHER
		val ID = setOf(TeacherFileKind.ID_FRONT, TeacherFileKind.ID_BACK)
		val NO_ID = UUID(0, 0)
	}
}
