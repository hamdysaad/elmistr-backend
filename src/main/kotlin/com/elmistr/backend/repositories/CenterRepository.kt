package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Center
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface CenterRepository : BaseRepository<Center> {
	fun existsByIdAndActiveFalse(id: UUID): Boolean

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	fun findLockedById(id: UUID): Center?

	/** For adding someone or something to them. Locked against being deleted until the transaction ends. */
	@Lock(LockModeType.PESSIMISTIC_READ)
	fun findSharedByIdIn(ids: Collection<UUID>): List<Center>

	/** How many teachers, students and groups belong to it, without deleted ones. */
	@Query(
		"""
		select count(*) from (
			select center_id from teacher_centers where center_id = :id
			union all select center_id from user_centers where center_id = :id
			union all select cc.center_id from child_centers cc join children c on c.id = cc.child_id where cc.center_id = :id and c.deleted_at is null
			union all select center_id from teaching_groups where center_id = :id and deleted_at is null
			union all select center_id from seasons where center_id = :id and deleted_at is null
		) uses
		""",
		nativeQuery = true,
	)
	fun countUses(id: UUID): Long
}
