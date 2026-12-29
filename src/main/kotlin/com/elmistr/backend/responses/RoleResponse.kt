package com.elmistr.backend.responses

import com.elmistr.backend.entities.Role
import com.elmistr.backend.enums.Permission
import com.elmistr.backend.enums.RoleName

data class RoleResponse(val id: Long, val name: RoleName, val permissions: Set<Permission>)

fun Role.toResponse() = RoleResponse(requireId(), name, effectivePermissions().toSortedSet())
