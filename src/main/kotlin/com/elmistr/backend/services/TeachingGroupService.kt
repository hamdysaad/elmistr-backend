package com.elmistr.backend.services

import com.elmistr.backend.entities.Center
import com.elmistr.backend.entities.GroupStudent
import com.elmistr.backend.entities.TeacherPrice
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.GroupSessionRepository
import com.elmistr.backend.repositories.GroupStudentRepository
import com.elmistr.backend.repositories.TeacherPriceRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.CreateGroupRequest
import com.elmistr.backend.requests.UpdateGroupRequest
import com.elmistr.backend.responses.GroupDetailsResponse
import com.elmistr.backend.responses.GroupResponse
import com.elmistr.backend.responses.SeasonOption
import com.elmistr.backend.responses.StudyGroupResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.responses.toTeacherOption
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** The groups a teacher teaches, and when they meet. Those in the season of a center are changed by the center. */
@Service
@Transactional
class TeachingGroupService(
	private val groups: TeachingGroupRepository,
	private val prices: TeacherPriceRepository,
	private val seasons: SeasonService,
	private val seats: GroupStudentRepository,
	private val users: UserRepository,
	private val children: ChildRepository,
	private val sessions: GroupSessionRepository,
	private val slots: SlotService,
	private val progress: ProgressService,
	private val plans: PlanService,
) : BaseService() {

	/** With [byTeacher], one in a season that has ended needs a plan. */
	@Transactional(readOnly = true)
	fun get(teacherId: UUID, id: UUID, byTeacher: Boolean = false): GroupDetailsResponse =
		details(find(teacherId, id).also { if (byTeacher) plans.requireMayOpen(it.season) })

	/** The groups a student is in, also in seasons that have ended. The latest first. */
	@Transactional(readOnly = true)
	fun ofStudent(kind: StudentKind, id: UUID): List<StudyGroupResponse> {
		if (kind == StudentKind.USER && !users.existsById(id)) throw NotFoundException(ErrorCode.USER_NOT_FOUND)
		if (kind == StudentKind.CHILD && !children.existsById(id)) throw NotFoundException(ErrorCode.CHILD_NOT_FOUND)
		return seatsOf(kind, id).map(::toStudyGroup)
	}

	/** Another user's child is "not found". */
	@Transactional(readOnly = true)
	fun ofOwnChild(userId: UUID, id: UUID): List<StudyGroupResponse> {
		if (children.findByIdAndUserId(id, userId) == null) throw NotFoundException(ErrorCode.CHILD_NOT_FOUND)
		return ofStudent(StudentKind.CHILD, id)
	}

	fun seatsOf(kind: StudentKind, id: UUID): List<GroupStudent> = if (kind == StudentKind.USER) seats.findOfUser(id) else seats.findOfChild(id)

	fun toStudyGroup(seat: GroupStudent): StudyGroupResponse {
		val group = seat.teachingGroup
		val season = group.season
		val price = priceOf(group)
		return StudyGroupResponse(
			group.teacher.toTeacherOption(),
			SeasonOption(season.requireId(), season.startDate, season.endDate, season.status()),
			group.toResponse(price), seat.paysFor, seat.paidInCash, seat.toResponse(price).pricePerSession,
		)
	}

	fun create(teacherId: UUID, seasonId: UUID, request: CreateGroupRequest): GroupResponse {
		val teacher = seasons.lock(teacherId)
		val season = seasons.findOpen(teacherId, seasonId)
		val center = centerFor(teacher, request.place, request.centerId)
		val group = TeachingGroup(season, teacher, request.name.trim(), request.grade, request.place, center, request.seats)
		return add(group, request.slotIds)
	}

	/** Its teacher must be locked. The same goes for the two below. */
	fun add(group: TeachingGroup, slotIds: Set<UUID>): GroupResponse {
		requireTeaches(group.teacher, group.grade)
		takeSlots(group, slotIds)
		groups.saveAndFlush(group)
		return group.toResponse(priceOf(group))
	}

	/** Checks only what changes, so a group keeps working after its teacher stops offering its grade. */
	fun change(group: TeachingGroup, name: String?, grade: String?, seats: Int?, slotIds: Set<UUID>?): GroupResponse {
		name?.let { group.name = it.trim() }
		grade?.takeIf { it != group.grade }?.let {
			requireTeaches(group.teacher, it)
			if (group.students.any { seat -> !fits(seat.studentGrade, it) }) throw ConflictException(ErrorCode.STUDENT_OTHER_GRADE)
			group.grade = it
		}
		seats?.let {
			if (it < group.students.size) throw ConflictException(ErrorCode.GROUP_FULL)
			group.seats = it
		}
		slotIds?.let { takeSlots(group, it) }
		groups.flush()
		return group.toResponse(priceOf(group))
	}

	fun remove(group: TeachingGroup) {
		if (group.students.isNotEmpty()) throw ConflictException(ErrorCode.GROUP_HAS_STUDENTS)
		if (sessions.existsByTeachingGroupId(group.requireId())) throw ConflictException(ErrorCode.GROUP_HAS_SESSIONS)
		// So another group can meet then.
		slots.copy(group)
		group.markDeleted()
	}

	/** The place, like everything else, is only checked when it changes. */
	fun update(teacherId: UUID, id: UUID, request: UpdateGroupRequest): GroupResponse {
		val teacher = seasons.lock(teacherId)
		val group = findOpen(teacherId, id)
		val place = request.place ?: group.place
		if (place != group.place || (request.centerId != null && request.centerId != group.center?.id)) {
			group.center = centerFor(teacher, place, request.centerId)
			group.place = place
		}
		return change(group, request.name, request.grade, request.seats, request.slotIds)
	}

	fun delete(teacherId: UUID, id: UUID) {
		remove(findOpen(teacherId, id))
	}

	/** For changing it. See [SeasonService.findOpen]. */
	fun findOpen(teacherId: UUID, id: UUID): TeachingGroup = findTaught(teacherId, id).also {
		seasons.requireOwn(it.season)
		plans.requireUnlocked(it)
	}

	/** For its lessons, which the teacher also gives in the season of a center, and while they are paid after a plan has ended. */
	fun findTaught(teacherId: UUID, id: UUID): TeachingGroup {
		seasons.lock(teacherId)
		return find(teacherId, id).also {
			seasons.requireOpen(it.season)
			plans.requireMayTeach(it)
		}
	}

	/** With [centerId], the progress of the students is only that at the center. */
	fun details(group: TeachingGroup, centerId: UUID? = null): GroupDetailsResponse {
		val price = priceOf(group)
		val students = group.students.sortedBy { it.fullName }
		return GroupDetailsResponse(
			group.toResponse(price), students.map { it.toResponse(price) }, progress.of(listOf(group)).first, progress.of(group, students, centerId),
		)
	}

	fun priceOf(group: TeachingGroup): TeacherPrice? =
		prices.findByUserId(group.teacher.requireId()).find { it.grade == group.grade && it.place == group.place }

	/** A student who has not said what they study may join any group. */
	fun fits(studentGrade: String?, groupGrade: String) = studentGrade == null || studentGrade == groupGrade

	private fun find(teacherId: UUID, id: UUID): TeachingGroup = groups.findOwn(id, teacherId).orNotFound(ErrorCode.GROUP_NOT_FOUND)

	private fun requireTeaches(teacher: User, grade: String) {
		if (grade !in teacher.grades) throw BadRequestException(ErrorCode.GRADE_NOT_TAUGHT)
	}

	/** Null for a place that is not a center. */
	private fun centerFor(teacher: User, place: TeachingPlace, centerId: UUID?): Center? {
		if (teacher.teachingPlaces.none { it.place == place }) throw BadRequestException(ErrorCode.PLACE_NOT_TAUGHT)
		if (place != TeachingPlace.CENTER) return null
		return (if (centerId == null) teacher.centers.singleOrNull() else teacher.centers.find { it.id == centerId })
			?: throw BadRequestException(ErrorCode.INVALID_CENTER)
	}

	/** From the slots of the season, which were added before. Those the group had and that are left out are free again. */
	private fun takeSlots(group: TeachingGroup, ids: Set<UUID>) {
		val all = slots.of(group.season)
		val wanted = ids.map { id -> all.keys.find { it.id == id }.orNotFound(ErrorCode.SLOT_NOT_FOUND) }
		wanted.firstNotNullOfOrNull { slot -> all[slot]?.takeIf { it !== group } }?.let { throw ConflictException(ErrorCode.SLOT_TAKEN, it.name) }
		// Only the slots of a center can overlap.
		if (wanted.withIndex().any { (index, slot) -> wanted.drop(index + 1).any(slot::overlaps) }) throw ConflictException(ErrorCode.SLOT_TAKEN, group.name)
		// The teacher can have got a group at this time in another season since the slot was added.
		seasons.requireNoClash(group, wanted, group.season.startDate, group.season.endDate)
		group.slots.removeIf { it !in wanted }
		group.slots += wanted
	}
}
