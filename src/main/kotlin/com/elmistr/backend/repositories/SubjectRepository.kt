package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Subject
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface SubjectRepository : CatalogRepository<Subject> {
	@Query("select count(*) from teacher_subjects where subject = :code", nativeQuery = true)
	override fun countUses(code: String): Long

	@Modifying
	@Query("update subjects set deleted_at = null where code = :code and deleted_at is not null", nativeQuery = true)
	override fun restore(code: String): Int
}
