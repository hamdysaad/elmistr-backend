package com.elmistr.backend.services

import com.elmistr.backend.entities.CatalogEntry
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.CatalogRepository
import com.elmistr.backend.repositories.containsText
import com.elmistr.backend.repositories.hasValue
import com.elmistr.backend.requests.CatalogFilter
import com.elmistr.backend.requests.CreateCatalogEntryRequest
import com.elmistr.backend.requests.UpdateCatalogEntryRequest
import com.elmistr.backend.responses.CatalogEntryResponse
import com.elmistr.backend.responses.CatalogOption
import com.elmistr.backend.responses.toResponse
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.repository.findByIdOrNull
import org.springframework.transaction.annotation.Transactional

/** Lists that admins manage, such as grades. They belong to nobody, so everyone allowed to use one sees all of it. */
@Transactional
abstract class CatalogService<Entry : CatalogEntry>(
	private val entries: CatalogRepository<Entry>,
	notFound: ErrorCode,
	private val codeInUse: ErrorCode,
	private val inUse: ErrorCode,
	private val invalid: ErrorCode,
) : CrudService<Entry, CatalogFilter, CreateCatalogEntryRequest, UpdateCatalogEntryRequest, CatalogEntryResponse>(entries, notFound) {

	protected abstract fun newEntry(code: String, nameEn: String, nameAr: String, sortOrder: Int): Entry

	override val sortable get() = listOf("code", "nameEn", "nameAr", "sortOrder", "createdAt").associateWith { listOf(it) }

	override fun visibleTo(userId: Long): Specification<Entry> = Specification.unrestricted()
	override fun matching(filter: CatalogFilter): Specification<Entry> =
		containsText<Entry>(filter.search, "code", "nameEn", "nameAr").and(hasValue("active", filter.active))

	override fun findOne(userId: Long, id: Long): Entry? = entries.findByIdOrNull(id)
	override fun respond(entity: Entry): CatalogEntryResponse = entity.toResponse()
	override fun defaultSort(): Sort = Sort.by("sortOrder", "id")

	override fun newEntity(userId: Long, request: CreateCatalogEntryRequest): Entry {
		if (entries.existsByCode(request.code)) throw ConflictException(codeInUse)
		return newEntry(request.code, request.nameEn.trim(), request.nameAr.trim(), request.sortOrder)
	}

	override fun applyUpdate(entity: Entry, request: UpdateCatalogEntryRequest) {
		request.nameEn?.let { entity.nameEn = it.trim() }
		request.nameAr?.let { entity.nameAr = it.trim() }
		request.sortOrder?.let { entity.sortOrder = it }
		request.active?.let { entity.active = it }
	}

	/** The database refuses while anything refers to the entry, even something added at this moment. */
	fun delete(userId: Long, id: Long) {
		entries.delete(find(userId, id))
		try {
			entries.flush()
		} catch (_: DataIntegrityViolationException) {
			throw ConflictException(inUse)
		}
	}

	@Transactional(readOnly = true)
	fun options(language: String): List<CatalogOption> =
		entries.findAll(defaultSort()).map { CatalogOption(it.code, if (language == "ar") it.nameAr else it.nameEn, it.active) }

	/** For codes someone is choosing now. */
	@Transactional(readOnly = true)
	fun requireActive(codes: Collection<String>) {
		if (codes.isEmpty()) return
		val active = entries.findAll().filter { it.active }.map { it.code }
		if (!active.containsAll(codes)) throw BadRequestException(invalid)
	}

	/** Every code with its place in the list. */
	@Transactional(readOnly = true)
	fun positions(): Map<String, Int> = entries.findAll(defaultSort()).withIndex().associate { (position, entry) -> entry.code to position }
}
