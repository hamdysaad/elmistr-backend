package com.elmistr.backend.controllers

import com.elmistr.backend.responses.BaseResponse
import org.springframework.security.access.prepost.PreAuthorize
import com.elmistr.backend.requests.CatalogFilter
import com.elmistr.backend.requests.CreateCatalogEntryRequest
import com.elmistr.backend.requests.UpdateCatalogEntryRequest
import com.elmistr.backend.responses.CatalogEntryResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.CatalogService
import io.swagger.v3.oas.annotations.Operation
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import java.util.UUID

const val CATALOG_SORT = "Sort by `code`, `nameEn`, `nameAr`, `sortOrder` (the default) or `createdAt`."

/** Endpoints for managing a [CatalogService]. */
abstract class CatalogController(private val catalog: CatalogService<*>) :
	CrudController<CatalogFilter, CreateCatalogEntryRequest, UpdateCatalogEntryRequest, CatalogEntryResponse>(catalog) {

	@Operation(summary = "Delete", description = "Only while nobody uses it. Otherwise set `active` to false. Adding the same code again brings it back.")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority(this.access.delete)")
	open fun delete(@PathVariable id: UUID): BaseResponse<Void> = done { catalog.delete(id) }
}
