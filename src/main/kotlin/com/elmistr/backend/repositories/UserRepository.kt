package com.elmistr.backend.repositories

import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.UserStatus
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query

interface UserRepository : JpaRepository<User, Long> {
	fun findByEmail(email: String): User?
	fun findByPhone(phone: String): User?

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	fun findLockedById(id: Long): User?

	@Query("select count(u) > 0 from User u join u.roles r where r.name = :role")
	fun existsByRole(role: RoleName): Boolean

	/** An empty [search] matches everyone. */
	@Query(
		"""
		select u from User u
		where (:status is null or u.status = :status)
		  and (:role is null or exists (select 1 from u.roles r where r.name = :role))
		  and (locate(:search, lower(u.fullName)) > 0
		       or locate(:search, u.email) > 0
		       or locate(:search, u.phone) > 0)
		""",
	)
	fun search(search: String, role: RoleName?, status: UserStatus?, pageable: Pageable): Page<User>
}
