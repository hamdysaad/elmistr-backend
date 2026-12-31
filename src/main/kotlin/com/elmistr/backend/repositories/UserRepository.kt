package com.elmistr.backend.repositories

import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.UserStatus
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface UserRepository : JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {
	fun findByEmail(email: String): User?
	fun findByPhone(phone: String): User?

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	fun findLockedById(id: UUID): User?

	@Query("select count(u) > 0 from User u join u.roles r where r.name = :role")
	fun existsByRole(role: RoleName): Boolean

	/** Its teachers. An empty [search] matches everyone. */
	@Query("select u from User u join u.centers c where c.id = :centerId and locate(:search, lower(concat(u.firstName, ' ', u.lastName))) > 0")
	fun findByCenter(centerId: UUID, search: String, pageable: Pageable): Page<User>

	fun findByManagedCenterIdOrderById(centerId: UUID): List<User>

	/** An empty [search] matches everyone. */
	@Query(
		"""
		select u from User u
		where (:status is null or u.status = :status)
		  and (:awaitingReview = false or (u.status = PENDING_APPROVAL and u.reviewRequestedAt is not null))
		  and (:role is null or exists (select 1 from u.roles r where r.name = :role))
		  and (locate(:search, lower(concat(u.firstName, ' ', u.lastName))) > 0
		       or locate(:search, u.email) > 0
		       or locate(:search, u.phone) > 0)
		""",
	)
	fun search(search: String, role: RoleName?, status: UserStatus?, awaitingReview: Boolean, pageable: Pageable): Page<User>
}
