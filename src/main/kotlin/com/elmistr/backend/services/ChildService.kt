package com.elmistr.backend.services

import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.entities.Child
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.BookingRepository
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.GroupStudentRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.repositories.containsText
import com.elmistr.backend.repositories.hasValue
import com.elmistr.backend.requests.ChildFilter
import com.elmistr.backend.requests.CreateChildRequest
import com.elmistr.backend.requests.UpdateChildRequest
import com.elmistr.backend.responses.ChildDetailsResponse
import com.elmistr.backend.responses.ChildResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.toDetails
import com.elmistr.backend.responses.toResponse
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** A user sees only their own children. */
@Service
@Transactional
class ChildService(
	private val children: ChildRepository,
	private val users: UserRepository,
	private val gradeService: GradeService,
	private val seats: GroupStudentRepository,
	private val bookings: BookingRepository,
) :
	CrudService<Child, ChildFilter, CreateChildRequest, UpdateChildRequest, ChildResponse>(children, ErrorCode.CHILD_NOT_FOUND) {

	override val sortable get() = mapOf("name" to listOf("firstName", "lastName"), "createdAt" to listOf("createdAt"))

	override fun visibleTo(userId: UUID): Specification<Child> = hasValue("userId", userId)
	override fun matching(filter: ChildFilter): Specification<Child> =
		containsText<Child>(filter.search, "firstName", "lastName").and(hasValue("grade", filter.grade))
	override fun findOne(userId: UUID, id: UUID): Child? = children.findByIdAndUserId(id, userId)
	override fun respond(entity: Child): ChildResponse = entity.toResponse()

	override fun newEntity(userId: UUID, request: CreateChildRequest): Child {
		gradeService.requireActive(setOf(request.grade))
		// Locked, so sending the form twice at once adds one child.
		users.findLockedById(userId).orNotFound(ErrorCode.USER_NOT_FOUND)
		requireNewName(userId, "${request.firstName} ${request.lastName}")
		return Child(
			userId, request.firstName.trim(), request.lastName.trim(), request.grade, request.schoolType,
			request.school?.trim()?.ifEmpty { null },
		)
	}

	override fun applyUpdate(entity: Child, request: UpdateChildRequest) {
		val name = "${request.firstName ?: entity.firstName} ${request.lastName ?: entity.lastName}"
		// Children who already share a name can still be changed.
		if (Identifiers.name(name) != Identifiers.name(entity.fullName)) requireNewName(entity.userId, name)
		request.firstName?.let { entity.firstName = it.trim() }
		request.lastName?.let { entity.lastName = it.trim() }
		request.grade?.takeIf { it != entity.grade }?.let {
			gradeService.requireActive(setOf(it))
			entity.grade = it
		}
		request.schoolType?.let { entity.schoolType = it }
		request.school?.let { entity.school = it.trim().ifEmpty { null } }
	}

	private fun requireNewName(userId: UUID, name: String) {
		val wanted = Identifiers.name(name)
		if (children.findByUserIdOrderById(userId).any { Identifiers.name(it.fullName) == wanted }) throw ConflictException(ErrorCode.CHILD_EXISTS)
	}

	/** Also takes the child out of their groups. Locked first, so nobody can add them to something at this moment. */
	fun remove(userId: UUID, id: UUID) {
		val child = children.findLockedByIdAndUserId(id, userId).orNotFound(ErrorCode.CHILD_NOT_FOUND)
		if (bookings.existsRunning(id, null)) throw ConflictException(ErrorCode.STUDENT_HAS_BOOKING)
		// Loaded first, so the logs of these teachers and centers show that the child has left.
		child.teachers.size
		child.studyCenters.size
		seats.deleteAll(seats.findOfChild(id))
		child.markDeleted()
	}

	@Transactional(readOnly = true)
	fun listForAdmin(userId: UUID): List<ChildResponse> {
		if (!users.existsById(userId)) throw NotFoundException(ErrorCode.USER_NOT_FOUND)
		return children.findByUserIdOrderById(userId).map { it.toResponse() }
	}

	@Transactional(readOnly = true)
	fun searchForAdmin(filter: ChildFilter, page: Int, size: Int, sort: String?): PageResponse<ChildDetailsResponse> {
		val found = children.findAll(matching(filter), pageOf(page, size, sort, sortable, Sort.by(Sort.Direction.DESC, "id")))
		val owners = users.findAllById(found.map { it.userId }.toSet()).associateBy { it.requireId() }
		return found.map { it.toDetails(owners.getValue(it.userId)) }.toResponse()
	}

	@Transactional(readOnly = true)
	fun getForAdmin(id: UUID): ChildDetailsResponse {
		val child = children.findByIdOrNull(id).orNotFound(ErrorCode.CHILD_NOT_FOUND)
		return child.toDetails(users.findByIdOrNull(child.userId).orNotFound(ErrorCode.USER_NOT_FOUND))
	}
}
