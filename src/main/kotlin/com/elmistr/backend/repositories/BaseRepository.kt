package com.elmistr.backend.repositories

import com.elmistr.backend.entities.BaseEntity
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.repository.NoRepositoryBean
import java.util.UUID

/** For entities with a filtered list, see CrudService. */
@NoRepositoryBean
interface BaseRepository<Entity : BaseEntity> : JpaRepository<Entity, UUID>, JpaSpecificationExecutor<Entity>

/** Matches everything when [value] is null, which is how a filter is left out. */
fun <Entity : Any> hasValue(field: String, value: Any?) = Specification<Entity> { root, _, cb ->
	value?.let { cb.equal(root.get<Any>(field), it) }
}

/** Looks for [search] anywhere in the [fields], ignoring case. Fields are joined, so "omar has" finds Omar Hassan. */
fun <Entity : Any> containsText(search: String?, vararg fields: String) = Specification<Entity> { root, _, cb ->
	val text = search?.trim()?.lowercase()
	if (text.isNullOrEmpty()) return@Specification null
	val all = fields.map { cb.coalesce(root.get<String>(it), "") }.reduce { a, b -> cb.concat(cb.concat(a, " "), b) }
	// Not LIKE, where % and _ in the search would match anything.
	cb.greaterThan(cb.locate(cb.lower(all), text), 0)
}
