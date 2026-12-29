package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Center
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock

interface CenterRepository : BaseRepository<Center> {
	fun existsByIdAndActiveFalse(id: Long): Boolean

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	fun findLockedById(id: Long): Center?
}
