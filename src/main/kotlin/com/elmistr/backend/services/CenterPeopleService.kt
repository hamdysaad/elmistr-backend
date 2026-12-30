package com.elmistr.backend.services

import com.elmistr.backend.requests.AddOwnStudentRequest
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.entities.Student
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.TeacherPriceRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.SeasonRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.responses.AttendanceResponse
import com.elmistr.backend.responses.CenterStudentResponse
import com.elmistr.backend.responses.CenterTeacherResponse
import com.elmistr.backend.responses.GroupDetailsResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SeasonDetailsResponse
import com.elmistr.backend.responses.SeasonResponse
import com.elmistr.backend.responses.SessionDetailsResponse
import com.elmistr.backend.responses.SessionResponse
import com.elmistr.backend.responses.StudentResponse
import com.elmistr.backend.responses.StudyGroupResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.responses.toTeacherOption
import com.elmistr.backend.responses.toTeacherProfile
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** What a center account may see about the people of its center. Anyone else is "not found". */
@Service
@Transactional(readOnly = true)
class CenterPeopleService(
	private val users: UserRepository,
	private val children: ChildRepository,
	private val prices: TeacherPriceRepository,
	private val gradeService: GradeService,
	private val memberships: MembershipService,
	private val seasons: SeasonRepository,
	private val groups: TeachingGroupRepository,
	private val groupService: TeachingGroupService,
	private val seasonService: SeasonService,
	private val sessions: GroupSessionService,
) : BaseService() {

	/** One of its own, or someone in a group that meets there. */
	fun student(userId: UUID, kind: StudentKind, id: UUID): CenterStudentResponse {
		val centerId = centerOf(userId)
		if (kind == StudentKind.USER) {
			val user = users.findByIdOrNull(id)?.takeIf { it.learnsAt(centerId) || comesTo(centerId, kind, id) }.orNotFound(ErrorCode.USER_NOT_FOUND)
			return CenterStudentResponse(kind, id, user.fullName, user.grade, null, null, null, null, user.teachersAt(centerId), user.learnsAt(centerId))
		}
		val child = children.findByIdOrNull(id)?.takeIf { it.learnsAt(centerId) || comesTo(centerId, kind, id) }.orNotFound(ErrorCode.CHILD_NOT_FOUND)
		// A teacher can add a child to any phone number, so a group alone must not show whose it is.
		val manager = if (child.learnsAt(centerId)) users.findByIdOrNull(child.userId) else null
		return CenterStudentResponse(
			kind, id, "${child.firstName} ${child.lastName}".trim(), child.grade, child.schoolType, child.school,
			manager?.fullName?.ifEmpty { null }, manager?.relation, child.teachersAt(centerId), child.learnsAt(centerId),
		)
	}

	/**
	 * Adds the student whose name and account both match. Which of the two was wrong is not said, and nobody can be
	 * searched for, because a center must not find out who else uses the app.
	 */
	@Transactional
	fun addStudent(userId: UUID, request: AddOwnStudentRequest): CenterStudentResponse {
		val centerId = centerOf(userId)
		val user = findByIdentifier(request.identifier)
			?.takeIf { it.status == UserStatus.ACTIVE && RoleName.USER in it.roleNames() && !it.isPrivileged() }
			.orNotFound(ErrorCode.STUDENT_NOT_FOUND)
		val name = Identifiers.name(request.name)
		val candidates = listOf(Candidate(StudentKind.USER, user.requireId(), user.firstName, user.fullName)) +
			children.findByUserIdOrderById(user.requireId()).map { Candidate(StudentKind.CHILD, it.requireId(), it.firstName, "${it.firstName} ${it.lastName}") }
		val matching = candidates.filter { Identifiers.name(it.fullName) == name }.ifEmpty { candidates.filter { Identifiers.name(it.firstName) == name } }
		if (matching.size > 1) throw ConflictException(ErrorCode.SEVERAL_STUDENTS)
		val student = matching.singleOrNull().orNotFound(ErrorCode.STUDENT_NOT_FOUND)
		memberships.addCenter(userId, student.kind, student.id, centerId)
		return student(userId, student.kind, student.id)
	}

	/** They only leave this center: their account and teachers stay. */
	@Transactional
	fun removeStudent(userId: UUID, kind: StudentKind, id: UUID) {
		if (!student(userId, kind, id).ownStudent) throw NotFoundException(ErrorCode.STUDENT_NOT_FOUND)
		memberships.removeCenter(userId, kind, id, centerOf(userId))
	}

	private class Candidate(val kind: StudentKind, val id: UUID, val firstName: String, val fullName: String)

	private fun findByIdentifier(identifier: String): User? =
		if ('@' in identifier) users.findByEmail(Identifiers.email(identifier))
		else Identifiers.phoneOrNull(identifier)?.let(users::findByPhone)

	fun teacher(userId: UUID, id: UUID): CenterTeacherResponse {
		val teacher = findTeacher(centerOf(userId), id)
		val positions = gradeService.positions()
		return CenterTeacherResponse(
			id, teacher.fullName, teacher.toTeacherProfile(positions),
			prices.findByUserId(id).filter { it.place == TeachingPlace.CENTER }.sortedBy { positions[it.grade] }.map { it.toResponse() },
		)
	}

	/** Those who learn both with this teacher and at the center, and everyone in the teacher's groups there. */
	fun studentsOfTeacher(userId: UUID, id: UUID, page: Int, size: Int): PageResponse<StudentResponse> {
		val centerId = centerOf(userId)
		findTeacher(centerId, id)
		return memberships.studentsAtCenter(centerId, page, size, teacherId = id)
	}

	/** Only the seasons with groups that meet at the center, counting only those groups. */
	fun seasonsOfTeacher(userId: UUID, id: UUID): List<SeasonResponse> {
		val centerId = centerOf(userId)
		findTeacher(centerId, id)
		return seasons.findOfTeacher(id).mapNotNull { season ->
			season.groupsAt(centerId, id).ifEmpty { null }?.let(season::toResponse)
		}
	}

	fun seasonOfTeacher(userId: UUID, id: UUID, seasonId: UUID): SeasonDetailsResponse {
		val centerId = centerOf(userId)
		findTeacher(centerId, id)
		val season = seasons.findOfTeacher(id).find { it.id == seasonId && it.groupsAt(centerId, id).isNotEmpty() }.orNotFound(ErrorCode.SEASON_NOT_FOUND)
		val groups = season.groupsAt(centerId, id)
		return seasonService.details(season, groups, groupService::priceOf)
	}

	/** With everyone in it, also those who are not students of the center: they come there for this group. */
	fun groupOfTeacher(userId: UUID, id: UUID, groupId: UUID): GroupDetailsResponse {
		val centerId = centerOf(userId)
		findTeacher(centerId, id)
		val group = groups.findOwn(groupId, id)?.takeIf { it.meetsAt(centerId) }.orNotFound(ErrorCode.GROUP_NOT_FOUND)
		return groupService.details(group, centerId)
	}

	/** Only the groups that meet at the center. */
	fun groupsOfStudent(userId: UUID, kind: StudentKind, id: UUID): List<StudyGroupResponse> {
		val centerId = centerOf(userId)
		student(userId, kind, id)
		return groupService.seatsOf(kind, id).filter { it.teachingGroup.meetsAt(centerId) }.map(groupService::toStudyGroup)
	}

	/** Only those of groups that meet at the center. */
	fun sessionsOfTeacher(userId: UUID, id: UUID, filter: SessionFilter, page: Int, size: Int): PageResponse<SessionResponse> {
		val centerId = centerOf(userId)
		findTeacher(centerId, id)
		return sessions.list(id, filter, page, size, centerId)
	}

	fun sessionOfTeacher(userId: UUID, id: UUID, sessionId: UUID): SessionDetailsResponse {
		val centerId = centerOf(userId)
		findTeacher(centerId, id)
		return sessions.get(id, sessionId, centerId)
	}

	fun attendanceOfStudent(userId: UUID, kind: StudentKind, id: UUID, page: Int, size: Int): AttendanceResponse {
		student(userId, kind, id)
		return sessions.ofStudent(kind, id, page, size, withNotes = true, centerId = centerOf(userId))
	}

	private fun comesTo(centerId: UUID, kind: StudentKind, id: UUID) = groupService.seatsOf(kind, id).any { it.teachingGroup.meetsAt(centerId) }
	private fun Season.groupsAt(centerId: UUID, teacherId: UUID) = groupsOf(teacherId).filter { it.meetsAt(centerId) }
	private fun TeachingGroup.meetsAt(centerId: UUID) = center?.id == centerId

	private fun centerOf(userId: UUID): UUID = users.findByIdOrNull(userId)?.managedCenterId.orNotFound(ErrorCode.CENTER_NOT_FOUND)

	private fun findTeacher(centerId: UUID, id: UUID): User =
		users.findByIdOrNull(id)?.takeIf { it.teachesAt(centerId) }.orNotFound(ErrorCode.USER_NOT_FOUND)

	private fun User.teachesAt(centerId: UUID) = centers.any { it.id == centerId }
	private fun Student.learnsAt(centerId: UUID) = studyCenters.any { it.id == centerId }
	private fun Student.teachersAt(centerId: UUID) = teachers.filter { it.teachesAt(centerId) }.sortedBy { it.fullName }.map { it.toTeacherOption() }
}
