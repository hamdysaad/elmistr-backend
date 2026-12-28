package com.elmistr.backend.services

import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.entities.Role
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.ForbiddenException
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.RoleRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.ChangePasswordRequest
import com.elmistr.backend.requests.CreateUserRequest
import com.elmistr.backend.requests.UpdateUserRequest
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.UserResponse
import com.elmistr.backend.responses.toResponse
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional
class UserService(
	private val users: UserRepository,
	private val roles: RoleRepository,
	private val passwordEncoder: PasswordEncoder,
	private val refreshTokens: RefreshTokenService,
) {
	/** Shared by registration, social sign-up, admin creation and the first super admin. Checks no permissions. */
	fun createAccount(
		fullName: String,
		email: String?,
		phone: String?,
		password: String?,
		roleNames: Set<RoleName>,
		status: UserStatus,
		emailVerified: Boolean = false,
	): User {
		val user = User(fullName = cleanName(fullName), passwordHash = password?.let(passwordEncoder::encode), status = status)
		email?.let { changeEmail(user, it) }
		phone?.let { changePhone(user, it) }
		user.emailVerified = emailVerified && user.email != null
		user.roles = loadRoles(roleNames)
		return users.saveAndFlush(user)
	}

	@Transactional(readOnly = true)
	fun get(id: Long): UserResponse = find(id).toResponse()

	@Transactional(readOnly = true)
	fun search(search: String?, role: RoleName?, status: UserStatus?, page: Int, size: Int): PageResponse<UserResponse> {
		if (page < 0 || size !in 1..100) throw BadRequestException(ErrorCode.INVALID_PAGE)
		val pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"))
		return users.search(search.orEmpty().trim().lowercase(), role, status, pageable).map { it.toResponse() }.toResponse()
	}

	fun createByAdmin(actorId: Long, request: CreateUserRequest): UserResponse {
		requireMayGrant(find(actorId), request.roles)
		if (request.email == null && request.phone == null) {
			throw BadRequestException(ErrorCode.IDENTIFIER_REQUIRED)
		}
		return createAccount(
			request.fullName, request.email, request.phone, request.password, request.roles, UserStatus.ACTIVE,
		).toResponse()
	}

	fun updateByAdmin(actorId: Long, userId: Long, request: UpdateUserRequest): UserResponse {
		val target = find(userId)
		if (actorId != userId) requireMayManage(find(actorId), target)
		return applyUpdate(target, request)
	}

	fun updateOwnProfile(userId: Long, request: UpdateUserRequest): UserResponse = applyUpdate(find(userId), request)

	fun updateStatus(actorId: Long, userId: Long, status: UserStatus): UserResponse {
		requireNotSelf(actorId, userId)
		val target = find(userId)
		requireMayManage(find(actorId), target)
		target.status = status
		if (status != UserStatus.ACTIVE) refreshTokens.revokeAll(userId)
		return target.toResponse()
	}

	fun updateRoles(actorId: Long, userId: Long, roleNames: Set<RoleName>): UserResponse {
		requireNotSelf(actorId, userId)
		val actor = find(actorId)
		val target = find(userId)
		requireMayManage(actor, target)
		requireMayGrant(actor, roleNames)
		target.roles = loadRoles(roleNames)
		return target.toResponse()
	}

	/** Signs the user out everywhere, so a stolen session does not survive a password change. */
	fun changePassword(userId: Long, request: ChangePasswordRequest) {
		val user = find(userId)
		val currentHash = user.passwordHash
		if (currentHash != null && !passwordEncoder.matches(request.currentPassword.orEmpty(), currentHash)) {
			throw BadRequestException(ErrorCode.WRONG_PASSWORD)
		}
		user.passwordHash = passwordEncoder.encode(request.newPassword)
		refreshTokens.revokeAll(userId)
	}

	private fun applyUpdate(user: User, request: UpdateUserRequest): UserResponse {
		request.fullName?.let { user.fullName = cleanName(it) }
		request.email?.let { changeEmail(user, it) }
		request.phone?.let { changePhone(user, it) }
		return users.saveAndFlush(user).toResponse()
	}

	private fun changeEmail(user: User, raw: String) {
		val email = Identifiers.email(raw)
		if (email == user.email) return
		if (users.findByEmail(email) != null) throw ConflictException(ErrorCode.EMAIL_IN_USE)
		user.email = email
		user.emailVerified = false
	}

	private fun changePhone(user: User, raw: String) {
		val phone = Identifiers.phone(raw)
		if (phone == user.phone) return
		if (users.findByPhone(phone) != null) throw ConflictException(ErrorCode.PHONE_IN_USE)
		user.phone = phone
		user.phoneVerified = false
	}

	private fun cleanName(raw: String): String = raw.trim().ifEmpty { throw BadRequestException(ErrorCode.NAME_REQUIRED) }

	private fun find(id: Long): User = users.findByIdOrNull(id) ?: throw NotFoundException(ErrorCode.USER_NOT_FOUND)

	private fun loadRoles(names: Set<RoleName>): MutableSet<Role> {
		val found = roles.findByNameIn(names).toMutableSet()
		check(found.size == names.size) { "Roles missing from the database: ${names - found.map { it.name }.toSet()}" }
		return found
	}

	/** This also means the last super admin cannot be removed: nobody can demote or suspend themselves. */
	private fun requireNotSelf(actorId: Long, userId: Long) {
		if (actorId == userId) throw ForbiddenException(ErrorCode.CANNOT_CHANGE_SELF)
	}

	private fun requireMayManage(actor: User, target: User) {
		if (target.isPrivileged() && RoleName.SUPER_ADMIN !in actor.roleNames()) throw superAdminOnly()
	}

	private fun requireMayGrant(actor: User, roleNames: Set<RoleName>) {
		if (roleNames.any { it.isPrivileged } && RoleName.SUPER_ADMIN !in actor.roleNames()) throw superAdminOnly()
	}

	private fun superAdminOnly() = ForbiddenException(ErrorCode.SUPER_ADMIN_ONLY)
}
