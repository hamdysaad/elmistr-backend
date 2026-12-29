package com.elmistr.backend.repositories

import com.elmistr.backend.entities.CatalogEntry
import org.springframework.data.repository.NoRepositoryBean

@NoRepositoryBean
interface CatalogRepository<Entry : CatalogEntry> : BaseRepository<Entry> {
	fun existsByCode(code: String): Boolean
}
