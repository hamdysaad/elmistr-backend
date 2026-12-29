package com.elmistr.backend.services

import com.elmistr.backend.requests.AddOwnStudentRequest
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.entities.Student
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.TeacherPriceRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.responses.CenterStudentResponse
import com.elmistr.backend.responses.CenterTeacherResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.StudentResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.responses.toTeacherOption
import com.elmistr.backend.responses.toTeacherProfile
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** What a center account may see about the people of its center. Anyone else is "not found". */
@Service
@Transactional(readOnly = true)
class CenterPeopleService(
	private val users: UserRepository,
	private val children: ChildRepository,
	private val prices: TeacherPriceRepository,
	private val gradeService: GradeService,
	private val memberships: MembershipService,
) : BaseService() {

	fun student(userId: Long, kind: StudentKind, id: Long): CenterStudentResponse {
		val centerId = centerOf(userId)
		if (kind == StudentKind.USER) {
			val user = users.findByIdOrNull(id)?.takeIf { it.learnsAt(centerId) }.orNotFound(ErrorCode.USER_NOT_FOUND)
			return CenterStudentResponse(kind, id, user.fullName, user.grade, null, null, null, null, user.teachersAt(centerId))
		}
		val child = children.findByIdOrNull(id)?.takeIf { it.learnsAt(centerId) }.orNotFound(ErrorCode.CHILD_NOT_FOUND)
		val manager = users.findByIdOrNull(child.userId).orNotFound(ErrorCode.USER_NOT_FOUND)
		return CenterStudentResponse(
			kind, id, "${child.firstName} ${child.lastName}".trim(), child.grade, child.schoolType, child.school,
			manager.fullName, manager.relation, child.teachersAt(centerId),
		)
	}

	/**
	 * Adds the student whose name and account both match. Which of the two was wrong is not said, and nobody can be
	 * searched for, because a center must not find out who else uses the app.
	 */
	@Transactional
	fun addStudent(userId: Long, request: AddOwnStudentRequest): CenterStudentResponse {
		val centerId = centerOf(userId)
		val user = findByIdentifier(request.identifier)
			?.takeIf { it.status == UserStatus.ACTIVE && RoleName.USER in it.roleNames() && !it.isPrivileged() }
			.orNotFound(ErrorCode.STUDENT_NOT_FOUND)
		val name = request.name.simplified()
		val candidates = listOf(Candidate(StudentKind.USER, user.requireId(), user.firstName, user.fullName)) +
			children.findByUserIdOrderById(user.requireId()).map { Candidate(StudentKind.CHILD, it.requireId(), it.firstName, "${it.firstName} ${it.lastName}") }
		val matching = candidates.filter { it.fullName.simplified() == name }.ifEmpty { candidates.filter { it.firstName.simplified() == name } }
		if (matching.size > 1) throw ConflictException(ErrorCode.SEVERAL_STUDENTS)
		val student = matching.singleOrNull().orNotFound(ErrorCode.STUDENT_NOT_FOUND)
		memberships.addCenter(userId, student.kind, student.id, centerId)
		return student(userId, student.kind, student.id)
	}

	/** They only leave this center: their account and teachers stay. */
	@Transactional
	fun removeStudent(userId: Long, kind: StudentKind, id: Long) {
		student(userId, kind, id)
		memberships.removeCenter(userId, kind, id, centerOf(userId))
	}

	private class Candidate(val kind: StudentKind, val id: Long, val firstName: String, val fullName: String)

	private fun String.simplified() = trim().replace(Regex("\\s+"), " ").lowercase()

	private fun findByIdentifier(identifier: String): User? =
		if ('@' in identifier) users.findByEmail(Identifiers.email(identifier))
		else Identifiers.phoneOrNull(identifier)?.let(users::findByPhone)

	fun teacher(userId: Long, id: Long): CenterTeacherResponse {
		val teacher = findTeacher(centerOf(userId), id)
		val positions = gradeService.positions()
		return CenterTeacherResponse(
			id, teacher.fullName, teacher.toTeacherProfile(positions),
			prices.findByUserId(id).filter { it.place == TeachingPlace.CENTER }.sortedBy { positions[it.grade] }.map { it.toResponse() },
		)
	}

	/** Those who learn both with this teacher and at the center. */
	fun studentsOfTeacher(userId: Long, id: Long, page: Int, size: Int): PageResponse<StudentResponse> {
		val centerId = centerOf(userId)
		findTeacher(centerId, id)
		return memberships.studentsOfCenter(centerId, page, size, teacherId = id)
	}

	private fun centerOf(userId: Long): Long = users.findByIdOrNull(userId)?.managedCenterId.orNotFound(ErrorCode.CENTER_NOT_FOUND)

	private fun findTeacher(centerId: Long, id: Long): User =
		users.findByIdOrNull(id)?.takeIf { it.teachesAt(centerId) }.orNotFound(ErrorCode.USER_NOT_FOUND)

	private fun User.teachesAt(centerId: Long) = centers.any { it.id == centerId }
	private fun Student.learnsAt(centerId: Long) = studyCenters.any { it.id == centerId }
	private fun Student.teachersAt(centerId: Long) = teachers.filter { it.teachesAt(centerId) }.sortedBy { it.fullName }.map { it.toTeacherOption() }
}
