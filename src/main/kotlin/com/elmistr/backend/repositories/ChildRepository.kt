package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Child
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock

interface ChildRepository : BaseRepository<Child> {
	fun findByUserIdOrderById(userId: Long): List<Child>
	fun findByIdAndUserId(id: Long, userId: Long): Child?

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	fun findLockedByIdAndUserId(id: Long, userId: Long): Child?

	/** For adding the child to something. Locked against being deleted until the transaction ends. */
	@Lock(LockModeType.PESSIMISTIC_READ)
	fun findSharedById(id: Long): Child?
}
