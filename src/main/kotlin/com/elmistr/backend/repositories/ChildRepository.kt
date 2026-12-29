package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Child

interface ChildRepository : BaseRepository<Child> {
	fun findByUserIdOrderById(userId: Long): List<Child>
	fun findByIdAndUserId(id: Long, userId: Long): Child?
}
