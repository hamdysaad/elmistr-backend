package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Child
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import java.util.UUID

interface ChildRepository : BaseRepository<Child> {
	fun findByUserIdOrderById(userId: UUID): List<Child>
	fun findByIdAndUserId(id: UUID, userId: UUID): Child?

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	fun findLockedByIdAndUserId(id: UUID, userId: UUID): Child?

	/** For adding the child to something. Locked against being deleted until the transaction ends. */
	@Lock(LockModeType.PESSIMISTIC_READ)
	fun findSharedById(id: UUID): Child?
}
