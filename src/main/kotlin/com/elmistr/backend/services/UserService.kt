package com.elmistr.backend.services

import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.entities.Role
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.App
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.ForbiddenException
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.GroupStudentRepository
import com.elmistr.backend.repositories.RoleRepository
import com.elmistr.backend.repositories.TeacherFileRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.repositories.findByPhone
import com.elmistr.backend.requests.ChangePasswordRequest
import com.elmistr.backend.requests.CreateUserRequest
import com.elmistr.backend.requests.UpdateUserRequest
import com.elmistr.backend.requests.UpdateProfileRequest
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.UserResponse
import com.elmistr.backend.responses.toResponse
import java.time.Instant
import org.springframework.data.domain.Sort
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional
class UserService(
	private val users: UserRepository,
	private val roles: RoleRepository,
	private val passwordEncoder: PasswordEncoder,
	private val refreshTokens: RefreshTokenService,
	private val teacherFiles: TeacherFileRepository,
	private val subjectService: SubjectService,
	private val gradeService: GradeService,
	private val children: ChildRepository,
	private val groupStudents: GroupStudentRepository,
) : BaseService() {
	/** Shared by registration, social sign-up, admin creation and the first super admin. Checks no permissions. */
	fun createAccount(
		firstName: String,
		lastName: String,
		email: String?,
		phone: String?,
		password: String?,
		roleNames: Set<RoleName>,
		status: UserStatus,
		emailVerified: Boolean = false,
	): User {
		val user = User(firstName.trim(), lastName.trim(), status = status)
		user.giveRoles(loadRoles(roleNames))
		password?.let { setPassword(user, it) }
		email?.let { changeEmail(user, it) }
		phone?.let { changePhone(user, it) }
		user.emailVerified = emailVerified && user.email != null
		return users.saveAndFlush(user)
	}

	/** An account for a parent whose number a teacher gave. It has no name, because the teacher only knows the student's. */
	fun invite(phone: String): User =
		createAccount("", "", null, phone, null, setOf(RoleName.USER), UserStatus.ACTIVE).also { it.invitedAt = Instant.now() }

	/** For the owner of the number, who has just confirmed it with a code. What teachers added to the account stays. */
	fun takeOverInvited(user: User, firstName: String, lastName: String, password: String): User {
		user.firstName = firstName.trim()
		user.lastName = lastName.trim()
		user.invitedAt = null
		setPassword(user, password)
		user.touch()
		return users.saveAndFlush(user)
	}

	@Transactional(readOnly = true)
	fun get(id: UUID): UserResponse = find(id).toResponse()

	@Transactional(readOnly = true)
	fun search(
		search: String?, role: RoleName?, status: UserStatus?, awaitingReview: Boolean, page: Int, size: Int, sort: String?,
	): PageResponse<UserResponse> {
		val pageable = pageOf(page, size, sort, SORTABLE, default = Sort.by(Sort.Direction.DESC, "id"))
		return users.search(search.orEmpty().trim().lowercase(), role, status, awaitingReview, pageable).map { it.toResponse() }.toResponse()
	}

	fun createByAdmin(actorId: UUID, request: CreateUserRequest): UserResponse {
		requireMayGrant(find(actorId), request.roles)
		if (RoleName.CENTER in request.roles) throw BadRequestException(ErrorCode.CENTER_ROLE_FIXED)
		if (request.email == null && request.phone == null) {
			throw BadRequestException(ErrorCode.IDENTIFIER_REQUIRED)
		}
		return createAccount(
			request.firstName, request.lastName, request.email, request.phone, request.password, request.roles, UserStatus.ACTIVE,
		).toResponse()
	}

	fun updateByAdmin(actorId: UUID, userId: UUID, request: UpdateUserRequest): UserResponse {
		val target = find(userId)
		requireMayEdit(actorId, target)
		return applyUpdate(target, request)
	}

	/** For an admin who changes what this teacher teaches. Returns the same id. */
	@Transactional(readOnly = true)
	fun requireTeacher(actorId: UUID, id: UUID): UUID {
		val teacher = find(id)
		requireMayEdit(actorId, teacher)
		if (RoleName.TEACHER !in teacher.roleNames()) throw ConflictException(ErrorCode.NOT_A_TEACHER)
		return id
	}

	/** Everyone may edit themselves, but only a super admin may edit admins. */
	fun requireMayEdit(actorId: UUID, target: User) {
		if (actorId != target.requireId()) requireMayManage(find(actorId), target)
	}

	fun updateStatus(actorId: UUID, userId: UUID, status: UserStatus): UserResponse {
		requireNotSelf(actorId, userId)
		val target = find(userId)
		requireMayManage(find(actorId), target)
		if (target.status == UserStatus.PENDING_APPROVAL && status == UserStatus.ACTIVE) {
			teacherFiles.findByUserIdOrderById(userId).forEach { it.checkedAt = it.checkedAt ?: Instant.now() }
		}
		target.status = status
		if (status == UserStatus.ACTIVE) target.rejectionReason = null
		if (status == UserStatus.SUSPENDED) refreshTokens.revokeAll(userId)
		return target.toResponse()
	}

	/** The teacher stays pending, sees the reason and can send their photo and ID again. */
	fun rejectTeacher(actorId: UUID, userId: UUID, reason: String): UserResponse {
		// Locked, so it cannot cross with the teacher changing their documents.
		val target = users.findLockedById(userId).orNotFound(ErrorCode.USER_NOT_FOUND)
		requireMayManage(find(actorId), target)
		if (target.status != UserStatus.PENDING_APPROVAL || target.reviewRequestedAt == null) {
			throw ConflictException(ErrorCode.NOT_UNDER_REVIEW)
		}
		target.reviewRequestedAt = null
		target.rejectionReason = reason.trim()
		return target.toResponse()
	}

	fun updateRoles(actorId: UUID, userId: UUID, roleNames: Set<RoleName>): UserResponse {
		requireNotSelf(actorId, userId)
		val actor = find(actorId)
		val target = find(userId)
		requireMayManage(actor, target)
		requireMayGrant(actor, roleNames)
		if (RoleName.CENTER in roleNames + target.roleNames()) throw BadRequestException(ErrorCode.CENTER_ROLE_FIXED)
		val loaded = loadRoles(roleNames)
		// Read first, because a query after the change would already save it.
		val sameNumber = target.phone?.let(users::findAllByPhone).orEmpty()
		val sameEmail = target.email?.let(users::findAllByEmail).orEmpty()
		target.giveRoles(loaded)
		requireFree(sameNumber, target, ErrorCode.PHONE_IN_USE)
		requireFree(sameEmail, target, ErrorCode.EMAIL_IN_USE)
		target.touch()
		return target.toResponse()
	}

	fun updateOwnProfile(userId: UUID, request: UpdateProfileRequest): UserResponse {
		val user = find(userId)
		// Without a code, anyone could take a number that is not theirs.
		if (request.phone != null && !user.isPrivileged()) throw ForbiddenException(ErrorCode.ACCESS_DENIED)
		if ((request.relation != null || request.grade != null) && RoleName.USER !in user.roleNames()) {
			throw ForbiddenException(ErrorCode.ACCESS_DENIED)
		}
		request.relation?.let { user.relation = it }
		request.grade?.takeIf { it != user.grade }?.let { grade ->
			if (grade.isNotEmpty()) gradeService.requireActive(setOf(grade))
			user.grade = grade.ifEmpty { null }
		}
		if (request.email?.isEmpty() == true) {
			// Without a phone number the email is the only way back into the account.
			if (user.phone == null) throw BadRequestException(ErrorCode.IDENTIFIER_REQUIRED)
			user.email = null
			user.emailVerified = false
		}
		val email = request.email?.ifEmpty { null }
		return applyUpdate(user, UpdateUserRequest(request.firstName, request.lastName, email, request.phone))
	}

	fun updateSubjects(userId: UUID, subjects: Set<String>): UserResponse {
		val user = find(userId)
		subjectService.requireActive(subjects - user.subjects)
		user.subjects.retainAll(subjects)
		user.subjects.addAll(subjects)
		user.touch()
		return user.toResponse()
	}

	/** This device stays signed in, and the user chooses whether the others do. */
	fun changePassword(userId: UUID, sessionId: String, request: ChangePasswordRequest) {
		replacePassword(userId, request.currentPassword, request.newPassword)
		if (request.logOutOtherDevices) refreshTokens.revokeOthers(userId, sessionId)
	}

	/** Every way of setting a password goes through here. */
	fun setPassword(user: User, password: String) {
		user.passwordHash = passwordEncoder.encode(password)
		user.passwordChangedAt = Instant.now()
	}

	/** For a number its owner has just confirmed with a code. */
	fun setVerifiedPhone(userId: UUID, phone: String): UserResponse {
		val user = find(userId)
		// A teacher's account stays apart from that of the parent with the same number.
		if (user.inUserApp) users.findByPhone(phone, App.USER)?.takeIf { it.invitedAt != null }?.let { mergeInvited(it.requireId(), user) }
		changePhone(user, phone)
		user.phoneVerified = true
		return users.saveAndFlush(user).toResponse()
	}

	/**
	 * Moves the children that teachers added to [user], with their groups, and deletes the account made for the number.
	 * One that an admin has changed since is left alone, and then the number stays in use.
	 */
	private fun mergeInvited(invitedId: UUID, user: User) {
		val invited = users.findLockedById(invitedId) ?: return
		val mayHaveChildren = !user.isPrivileged() && RoleName.USER in user.roleNames()
		val unchanged = invited.invitedAt != null && invited.status == UserStatus.ACTIVE && invited.email == null &&
			invited.roleNames() == setOf(RoleName.USER) && groupStudents.findOfUser(invitedId).isEmpty()
		if (!mayHaveChildren || !unchanged) return
		user.teachers += invited.teachers
		user.studyCenters += invited.studyCenters
		children.findByUserIdOrderById(invitedId).forEach { it.userId = user.requireId() }
		// Before the deletion, and the deletion before the number is used again.
		children.flush()
		users.delete(invited)
		users.flush()
	}

	private fun replacePassword(userId: UUID, currentPassword: String?, newPassword: String) {
		val user = find(userId)
		val currentHash = user.passwordHash
		if (currentHash != null && !passwordEncoder.matches(currentPassword.orEmpty(), currentHash)) {
			throw BadRequestException(ErrorCode.WRONG_PASSWORD)
		}
		setPassword(user, newPassword)
	}

	private fun applyUpdate(user: User, request: UpdateUserRequest): UserResponse {
		request.firstName?.let { user.firstName = it.trim() }
		request.lastName?.let { user.lastName = it.trim() }
		request.email?.let { changeEmail(user, it) }
		request.phone?.let { changePhone(user, it) }
		return users.saveAndFlush(user).toResponse()
	}

	private fun changeEmail(user: User, raw: String) {
		val email = Identifiers.email(raw)
		if (email == user.email) return
		requireFree(users.findAllByEmail(email), user, ErrorCode.EMAIL_IN_USE)
		user.email = email
		user.emailVerified = false
	}

	private fun changePhone(user: User, raw: String) {
		val phone = Identifiers.phone(raw)
		if (phone == user.phone) return
		requireFree(users.findAllByPhone(phone), user, ErrorCode.PHONE_IN_USE)
		user.phone = phone
		user.phoneVerified = false
	}

	/** One number or email can have an account of a teacher and one of a user. */
	private fun requireFree(accounts: List<User>, user: User, code: ErrorCode) {
		if (accounts.any { it !== user && it.sharesAppWith(user) }) throw ConflictException(code)
	}

	private fun find(id: UUID): User = users.findByIdOrNull(id).orNotFound(ErrorCode.USER_NOT_FOUND)

	private fun loadRoles(names: Set<RoleName>): MutableSet<Role> {
		val found = roles.findByNameIn(names).toMutableSet()
		check(found.size == names.size) { "Roles missing from the database: ${names - found.map { it.name }.toSet()}" }
		return found
	}

	/** This also means the last super admin cannot be removed: nobody can demote or suspend themselves. */
	private fun requireNotSelf(actorId: UUID, userId: UUID) {
		if (actorId == userId) throw ForbiddenException(ErrorCode.CANNOT_CHANGE_SELF)
	}

	private fun requireMayManage(actor: User, target: User) {
		if (target.isPrivileged() && RoleName.SUPER_ADMIN !in actor.roleNames()) throw superAdminOnly()
	}

	private fun requireMayGrant(actor: User, roleNames: Set<RoleName>) {
		if (roleNames.any { it.isPrivileged } && RoleName.SUPER_ADMIN !in actor.roleNames()) throw superAdminOnly()
	}

	private fun superAdminOnly() = ForbiddenException(ErrorCode.SUPER_ADMIN_ONLY)

	private companion object {
		val SORTABLE = mapOf("name" to listOf("firstName", "lastName")) +
			listOf("email", "status", "createdAt", "reviewRequestedAt").associateWith { listOf(it) }
	}
}
