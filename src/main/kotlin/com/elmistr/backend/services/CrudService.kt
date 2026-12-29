package com.elmistr.backend.services

import com.elmistr.backend.entities.BaseEntity
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.BaseRepository
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.toResponse
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * List, get, create and update for one kind of [Entity]. `userId` is always the signed-in user, and
 * [visibleTo] and [findOne] decide what that user may see: everything else is "not found".
 *
 * There is no delete here, because each kind has its own rules. See [com.elmistr.backend.entities.KeptEntity].
 */
@Transactional
abstract class CrudService<Entity : BaseEntity, Filter : Any, Create : Any, Update : Any, Response : Any>(
	private val repository: BaseRepository<Entity>,
	private val notFound: ErrorCode,
) : BaseService() {
	/** The names a caller can sort by, each with the fields of [Entity] it stands for. */
	protected abstract val sortable: Map<String, List<String>>

	protected abstract fun visibleTo(userId: UUID): Specification<Entity>

	/** Filters left out of the request are null and must match everything. */
	protected abstract fun matching(filter: Filter): Specification<Entity>
	protected abstract fun findOne(userId: UUID, id: UUID): Entity?
	protected abstract fun newEntity(userId: UUID, request: Create): Entity

	/** Fields left out of the request are null and must not be changed. */
	protected abstract fun applyUpdate(entity: Entity, request: Update)
	protected abstract fun respond(entity: Entity): Response

	/** Used when the caller does not ask for an order. Oldest first, unless a service chooses another. */
	protected open fun defaultSort(): Sort = Sort.by("id")

	@Transactional(readOnly = true)
	fun list(userId: UUID, filter: Filter, page: Int, size: Int, sort: String?): PageResponse<Response> =
		repository.findAll(visibleTo(userId).and(matching(filter)), pageOf(page, size, sort, sortable, defaultSort()))
			.map { respond(it) }.toResponse()

	@Transactional(readOnly = true)
	fun get(userId: UUID, id: UUID): Response = respond(find(userId, id))

	fun create(userId: UUID, request: Create): Response = respond(repository.saveAndFlush(newEntity(userId, request)))

	fun update(userId: UUID, id: UUID, request: Update): Response {
		val entity = find(userId, id)
		applyUpdate(entity, request)
		// Sent to the database now, so a conflict fails here and the response has the new `updatedAt`.
		return respond(repository.saveAndFlush(entity))
	}

	protected fun find(userId: UUID, id: UUID): Entity = findOne(userId, id).orNotFound(notFound)
}
