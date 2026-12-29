package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Grade
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface GradeRepository : CatalogRepository<Grade> {
	@Query(
		"""
		select count(*) from (
			select grade from children where grade = :code and deleted_at is null
			union all select grade from users where grade = :code
			union all select grade from teacher_grades where grade = :code
			union all select grade from teacher_prices where grade = :code
			union all select grade from teaching_groups where grade = :code and deleted_at is null
		) uses
		""",
		nativeQuery = true,
	)
	override fun countUses(code: String): Long

	@Modifying
	@Query("update grades set deleted_at = null where code = :code and deleted_at is not null", nativeQuery = true)
	override fun restore(code: String): Int
}
