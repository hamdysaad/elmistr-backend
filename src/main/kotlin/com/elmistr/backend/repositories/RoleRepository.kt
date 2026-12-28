package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Role
import com.elmistr.backend.enums.RoleName
import org.springframework.data.jpa.repository.JpaRepository

interface RoleRepository : JpaRepository<Role, Long> {
	fun findByName(name: RoleName): Role?
	fun findByNameIn(names: Collection<RoleName>): List<Role>
}
