package com.elmistr.backend.services

import com.elmistr.backend.entities.Center
import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.GroupStudent
import com.elmistr.backend.entities.TeacherPrice
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.TeachingSession
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.GroupStudentRepository
import com.elmistr.backend.repositories.TeacherPriceRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.CreateGroupRequest
import com.elmistr.backend.requests.SlotRequest
import com.elmistr.backend.requests.UpdateGroupRequest
import com.elmistr.backend.responses.GroupDetailsResponse
import com.elmistr.backend.responses.GroupResponse
import com.elmistr.backend.responses.SessionOption
import com.elmistr.backend.responses.StudyGroupResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.responses.toTeacherOption
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** The groups in a teacher's own sessions, and when they meet. */
@Service
@Transactional
class TeachingGroupService(
	private val groups: TeachingGroupRepository,
	private val prices: TeacherPriceRepository,
	private val sessions: TeachingSessionService,
	private val seats: GroupStudentRepository,
	private val users: UserRepository,
	private val children: ChildRepository,
) : BaseService() {

	@Transactional(readOnly = true)
	fun get(teacherId: UUID, id: UUID): GroupDetailsResponse = details(find(teacherId, id))

	/** The groups a student is in, also in sessions that have ended. The latest first. */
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
		val session = group.session
		val price = priceOf(group)
		return StudyGroupResponse(
			users.findByIdOrNull(session.teacherId).orNotFound(ErrorCode.USER_NOT_FOUND).toTeacherOption(),
			SessionOption(session.requireId(), session.startDate, session.endDate, session.status()),
			group.toResponse(price), seat.paysFor, seat.paidInCash, seat.toResponse(price).pricePerSession,
		)
	}

	fun create(teacherId: UUID, sessionId: UUID, request: CreateGroupRequest): GroupResponse {
		val teacher = sessions.lock(teacherId)
		val session = sessions.findOpen(teacherId, sessionId)
		requireTeaches(teacher, request.grade)
		val center = centerFor(teacher, request.place, request.centerId)
		val group = TeachingGroup(session, request.name.trim(), request.grade, request.place, center, request.seats)
		setSlots(group, request.slots)
		groups.saveAndFlush(group)
		return group.toResponse(priceOf(group))
	}

	/** Checks only what changes, so a group keeps working after its teacher stops offering its grade or place. */
	fun update(teacherId: UUID, id: UUID, request: UpdateGroupRequest): GroupResponse {
		val teacher = sessions.lock(teacherId)
		val group = findOpen(teacherId, id)
		request.name?.let { group.name = it.trim() }
		request.grade?.takeIf { it != group.grade }?.let { grade ->
			requireTeaches(teacher, grade)
			if (group.students.any { !fits(it.studentGrade, grade) }) throw ConflictException(ErrorCode.STUDENT_OTHER_GRADE)
			group.grade = grade
		}
		val place = request.place ?: group.place
		if (place != group.place || (request.centerId != null && request.centerId != group.center?.id)) {
			group.center = centerFor(teacher, place, request.centerId)
			group.place = place
		}
		request.seats?.let {
			if (it < group.students.size) throw ConflictException(ErrorCode.GROUP_FULL)
			group.seats = it
		}
		request.slots?.let { setSlots(group, it) }
		groups.flush()
		return group.toResponse(priceOf(group))
	}

	fun delete(teacherId: UUID, id: UUID) {
		val group = findOpen(teacherId, id)
		if (group.students.isNotEmpty()) throw ConflictException(ErrorCode.GROUP_HAS_STUDENTS)
		group.markDeleted()
	}

	/** For changing it. See [TeachingSessionService.findOpen]. */
	fun findOpen(teacherId: UUID, id: UUID): TeachingGroup {
		sessions.lock(teacherId)
		return find(teacherId, id).also { sessions.requireOpen(it.session) }
	}

	fun details(group: TeachingGroup): GroupDetailsResponse {
		val price = priceOf(group)
		return GroupDetailsResponse(group.toResponse(price), group.students.sortedBy { it.fullName }.map { it.toResponse(price) })
	}

	fun priceOf(group: TeachingGroup): TeacherPrice? =
		prices.findByUserId(group.session.teacherId).find { it.grade == group.grade && it.place == group.place }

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

	private fun setSlots(group: TeachingGroup, requests: List<SlotRequest>) {
		val wanted = requests.map { slot(it, group.session) }
		for ((index, slot) in wanted.withIndex()) {
			if (wanted.drop(index + 1).any(slot::overlaps)) throw slotTaken(group)
			group.session.groups.find { other -> other !== group && other.slots.any(slot::overlaps) }?.let { throw slotTaken(it) }
		}
		group.slots.removeIf { saved -> wanted.none(saved::sameTimeAs) }
		group.slots += wanted.filter { new -> group.slots.none(new::sameTimeAs) }
	}

	private fun slot(request: SlotRequest, session: TeachingSession): GroupSlot {
		val start = request.startTime.hour * 60 + request.startTime.minute
		val inSession = request.date == null || request.date in session.startDate..session.endDate
		if ((request.day == null) == (request.date == null) || !inSession || start + request.minutes > MINUTES_IN_DAY) {
			throw BadRequestException(ErrorCode.INVALID_SLOT)
		}
		return GroupSlot(request.day ?: checkNotNull(request.date).dayOfWeek, request.date, start, request.minutes)
	}

	private fun slotTaken(group: TeachingGroup) = ConflictException(ErrorCode.SLOT_TAKEN, group.name)

	private companion object {
		const val MINUTES_IN_DAY = 24 * 60
	}
}
