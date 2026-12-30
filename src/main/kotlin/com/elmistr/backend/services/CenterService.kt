package com.elmistr.backend.services

import com.elmistr.backend.responses.toTeacherOption
import com.elmistr.backend.responses.TeacherOption
import com.elmistr.backend.requests.CreateCenterAccountRequest
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.entities.Center
import com.elmistr.backend.entities.TeacherPlace
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.CenterRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.repositories.containsText
import com.elmistr.backend.repositories.hasValue
import com.elmistr.backend.requests.CenterFilter
import com.elmistr.backend.requests.CreateCenterRequest
import com.elmistr.backend.requests.UpdateCenterRequest
import com.elmistr.backend.responses.CenterOption
import com.elmistr.backend.responses.CenterResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.UserResponse
import com.elmistr.backend.responses.toOption
import com.elmistr.backend.responses.toResponse
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** Centers belong to nobody, so everyone allowed to manage them sees all of them. */
@Service
@Transactional
class CenterService(
	private val centers: CenterRepository,
	private val users: UserRepository,
	private val userService: UserService,
	private val memberships: MembershipService,
	private val refreshTokens: RefreshTokenService,
) : CrudService<Center, CenterFilter, CreateCenterRequest, UpdateCenterRequest, CenterResponse>(centers, ErrorCode.CENTER_NOT_FOUND) {

	override val sortable get() = listOf("name", "teacherCount", "createdAt").associateWith { listOf(it) }

	override fun visibleTo(userId: UUID): Specification<Center> = Specification.unrestricted()
	override fun matching(filter: CenterFilter): Specification<Center> =
		containsText<Center>(filter.search, "name", "address").and(hasValue("active", filter.active))

	override fun findOne(userId: UUID, id: UUID): Center? = centers.findByIdOrNull(id)
	override fun respond(entity: Center): CenterResponse = entity.toResponse()
	override fun defaultSort(): Sort = Sort.by("name", "id")
	override fun newEntity(userId: UUID, request: CreateCenterRequest) =
		Center(request.name.trim(), request.address.trim(), request.lat, request.lng)

	override fun applyUpdate(entity: Center, request: UpdateCenterRequest) {
		request.name?.let { entity.name = it.trim() }
		request.address?.let { entity.address = it.trim() }
		request.lat?.let { entity.lat = it }
		request.lng?.let { entity.lng = it }
		if ((entity.lat == null) != (entity.lng == null)) throw BadRequestException(ErrorCode.INVALID_LOCATION)
	}

	/** While it is off nobody can newly choose it, and its accounts cannot sign in, but everyone who belongs to it stays. */
	fun updateStatus(userId: UUID, id: UUID, active: Boolean): CenterResponse = find(userId, id).also { it.active = active }.toResponse()

	/**
	 * Only while no teacher, student or group belongs to it. Locked first, so nobody can be added at this moment.
	 * Its accounts are suspended, and they, its images and its videos are kept with it.
	 */
	fun delete(id: UUID) {
		val center = centers.findLockedById(id).orNotFound(ErrorCode.CENTER_NOT_FOUND)
		if (centers.countUses(id) > 0) throw ConflictException(ErrorCode.CENTER_IN_USE)
		for (account in users.findByManagedCenterIdOrderById(id)) {
			account.status = UserStatus.SUSPENDED
			refreshTokens.revokeAll(account.requireId())
		}
		center.markDeleted()
	}

	/** Those a teacher can choose from. */
	@Transactional(readOnly = true)
	fun options(search: String?, page: Int, size: Int): PageResponse<CenterOption> =
		centers.findAll(matching(CenterFilter(search, active = true)), pageOf(page, size, null, sortable, defaultSort()))
			.map { it.toOption() }.toResponse()

	@Transactional(readOnly = true)
	fun teachers(userId: UUID, id: UUID, search: String?, page: Int, size: Int): PageResponse<UserResponse> {
		find(userId, id)
		return users.findByCenter(id, search.orEmpty().trim().lowercase(), pageOf(page, size, null, sortable, Sort.by("firstName", "lastName"))).map { it.toResponse() }.toResponse()
	}

	@Transactional(readOnly = true)
	fun accounts(userId: UUID, id: UUID): List<UserResponse> {
		find(userId, id)
		return users.findByManagedCenterIdOrderById(id).map { it.toResponse() }
	}

	/** Someone who can sign in to see the teachers and students of this center, and of no other. */
	fun addAccount(id: UUID, request: CreateCenterAccountRequest): UserResponse {
		if (centers.findSharedByIdIn(setOf(id)).isEmpty()) throw NotFoundException(ErrorCode.CENTER_NOT_FOUND)
		if (request.email == null && request.phone == null) throw BadRequestException(ErrorCode.IDENTIFIER_REQUIRED)
		val account = userService.createAccount(
			request.firstName, request.lastName, request.email, request.phone, request.password, setOf(RoleName.CENTER), UserStatus.ACTIVE,
		)
		account.managedCenterId = id
		return account.toResponse()
	}

	/** Signs the account out everywhere, because whoever knew the old password may still be signed in. */
	fun resetAccountPassword(userId: UUID, id: UUID, accountId: UUID, password: String) {
		find(userId, id)
		val account = users.findLockedById(accountId)?.takeIf { it.managedCenterId == id }.orNotFound(ErrorCode.USER_NOT_FOUND)
		userService.requireMayEdit(userId, account)
		userService.setPassword(account, password)
		refreshTokens.revokeAll(accountId)
	}

	/** The center that this person signs in for. */
	@Transactional(readOnly = true)
	fun own(userId: UUID): CenterResponse = findOwn(userId).toResponse().withGroupStudents()

	@Transactional(readOnly = true)
	fun ownTeachers(userId: UUID, search: String?, page: Int, size: Int, sort: String?): PageResponse<TeacherOption> {
		val pageable = pageOf(page, size, sort, mapOf("name" to listOf("firstName", "lastName")), Sort.by("firstName", "lastName"))
		return users.findByCenter(findOwn(userId).requireId(), search.orEmpty().trim().lowercase(), pageable).map { it.toTeacherOption() }.toResponse()
	}

	fun updateOwn(userId: UUID, request: UpdateCenterRequest): CenterResponse = update(userId, ownId(userId), request).withGroupStudents()

	/** The center's own list also has those who only come for a group, so its count does too. */
	private fun CenterResponse.withGroupStudents() = copy(studentCount = memberships.countAtCenter(id))

	@Transactional(readOnly = true)
	fun ownId(userId: UUID): UUID = findOwn(userId).requireId()

	private fun findOwn(userId: UUID): Center =
		users.findByIdOrNull(userId)?.managedCenterId?.let { centers.findByIdOrNull(it) }.orNotFound(ErrorCode.CENTER_NOT_FOUND)

	fun addTeacher(actorId: UUID, id: UUID, teacherId: UUID) {
		val teacher = lockTeacher(actorId, teacherId)
		find(actorId, id)
		setCenters(teacher, teacher.centers.mapTo(mutableSetOf()) { it.requireId() } + id)
		if (teacher.teachingPlaces.none { it.place == TeachingPlace.CENTER }) teacher.teachingPlaces += TeacherPlace(TeachingPlace.CENTER)
	}

	/** The teacher still teaches at centers, with the same prices, even if this was the last one. */
	fun removeTeacher(actorId: UUID, id: UUID, teacherId: UUID) {
		val teacher = lockTeacher(actorId, teacherId)
		find(actorId, id)
		if (teacher.centers.removeIf { it.id == id }) teacher.touch()
	}

	/** A center that is switched off can be kept, but not newly chosen. */
	fun setCenters(teacher: User, ids: Set<UUID>) {
		val chosen = centers.findSharedByIdIn(ids)
		if (chosen.size != ids.size || chosen.any { !it.active && it !in teacher.centers }) throw BadRequestException(ErrorCode.INVALID_CENTER)
		teacher.centers.retainAll(chosen.toSet())
		teacher.centers.addAll(chosen)
		teacher.touch()
	}

	private fun lockTeacher(actorId: UUID, teacherId: UUID): User {
		val teacher = users.findLockedById(teacherId).orNotFound(ErrorCode.USER_NOT_FOUND)
		userService.requireMayEdit(actorId, teacher)
		if (RoleName.TEACHER !in teacher.roleNames()) throw ConflictException(ErrorCode.NOT_A_TEACHER)
		return teacher
	}
}
