package com.elmistr.backend.repositories

import com.elmistr.backend.entities.CatalogEntry
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.repository.NoRepositoryBean
import java.util.UUID

@NoRepositoryBean
interface CatalogRepository<Entry : CatalogEntry> : BaseRepository<Entry> {
	fun existsByCode(code: String): Boolean
	fun findByCode(code: String): Entry?

	/** Locked against being deleted until the transaction ends. */
	@Lock(LockModeType.PESSIMISTIC_READ)
	fun findSharedByCodeInAndActiveTrue(codes: Collection<String>): List<Entry>

	/** Also one that is switched off. */
	@Lock(LockModeType.PESSIMISTIC_READ)
	fun findSharedByCode(code: String): Entry?

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	fun findLockedById(id: UUID): Entry?

	/** How many records refer to it, without deleted ones. */
	fun countUses(code: String): Long

	/** Undoes deleting it. Returns 0 when none with this code was deleted. */
	fun restore(code: String): Int
}
