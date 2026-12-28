package com.elmistr.backend.services

import com.elmistr.backend.enums.Permission
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.RoleRepository
import com.elmistr.backend.responses.RoleResponse
import com.elmistr.backend.responses.toResponse
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional
class RoleService(private val roles: RoleRepository) {

	@Transactional(readOnly = true)
	fun list(): List<RoleResponse> = roles.findAll().sortedBy { it.name }.map { it.toResponse() }

	fun updatePermissions(name: RoleName, permissions: Set<Permission>): RoleResponse {
		if (name == RoleName.SUPER_ADMIN) {
			throw BadRequestException(ErrorCode.SUPER_ADMIN_FIXED)
		}
		val role = roles.findByName(name) ?: throw NotFoundException(ErrorCode.ROLE_NOT_FOUND)
		role.permissions.retainAll(permissions)
		role.permissions.addAll(permissions)
		return role.toResponse()
	}
}
