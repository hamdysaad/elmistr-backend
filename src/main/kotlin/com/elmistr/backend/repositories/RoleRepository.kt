package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Role
import com.elmistr.backend.enums.RoleName
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface RoleRepository : JpaRepository<Role, UUID> {
	fun findByName(name: RoleName): Role?
	fun findByNameIn(names: Collection<RoleName>): List<Role>
}
