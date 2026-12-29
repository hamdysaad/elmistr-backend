package com.elmistr.backend.services

import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.UpdateTeachingRequest
import com.elmistr.backend.requests.UpdateTeacherProfileRequest
import com.elmistr.backend.responses.TeacherProfileResponse
import com.elmistr.backend.responses.toTeacherProfile
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** What a teacher tells users about themselves. */
@Service
@Transactional
class TeacherProfileService(
	private val users: UserRepository,
	private val placesAndPrices: PlacesAndPricesService,
	private val gradeService: GradeService,
	private val userService: UserService,
) : BaseService() {

	@Transactional(readOnly = true)
	fun get(userId: UUID): TeacherProfileResponse =
		users.findByIdOrNull(userId).orNotFound(ErrorCode.USER_NOT_FOUND).toTeacherProfile(gradeService.positions())

	fun update(userId: UUID, request: UpdateTeacherProfileRequest): TeacherProfileResponse {
		// Locked, so a price cannot be saved for a grade that is being removed.
		val user = users.findLockedById(userId).orNotFound(ErrorCode.USER_NOT_FOUND)
		request.about?.let { user.about = it.trim().ifEmpty { null } }
		request.yearsOfExperience?.let { user.yearsOfExperience = it }
		request.takingNewStudents?.let { user.takingNewStudents = it }
		request.grades?.let { setGrades(user, it) }
		return user.toTeacherProfile(gradeService.positions())
	}

	fun updateTeachingByAdmin(actorId: UUID, userId: UUID, request: UpdateTeachingRequest): TeacherProfileResponse {
		val user = users.findLockedById(userId).orNotFound(ErrorCode.USER_NOT_FOUND)
		userService.requireMayEdit(actorId, user)
		if (RoleName.TEACHER !in user.roleNames()) throw ConflictException(ErrorCode.NOT_A_TEACHER)
		userService.updateSubjects(userId, request.subjects)
		setGrades(user, request.grades)
		return user.toTeacherProfile(gradeService.positions())
	}

	private fun setGrades(user: User, grades: Set<String>) {
		gradeService.requireActive(grades - user.grades)
		user.grades.retainAll(grades)
		user.grades.addAll(grades)
		user.touch()
		placesAndPrices.removeOtherGrades(user.requireId(), grades)
	}
}
