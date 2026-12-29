package com.elmistr.backend.controllers

import org.springframework.security.access.prepost.PreAuthorize
import com.elmistr.backend.requests.CatalogFilter
import com.elmistr.backend.requests.CreateCatalogEntryRequest
import com.elmistr.backend.requests.UpdateCatalogEntryRequest
import com.elmistr.backend.responses.CatalogEntryResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.CatalogService
import io.swagger.v3.oas.annotations.Operation
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.ResponseStatus

const val CATALOG_SORT = "Sort by `code`, `nameEn`, `nameAr`, `sortOrder` (the default) or `createdAt`."

/** Endpoints for managing a [CatalogService]. */
abstract class CatalogController(private val catalog: CatalogService<*>) :
	CrudController<CatalogFilter, CreateCatalogEntryRequest, UpdateCatalogEntryRequest, CatalogEntryResponse>(catalog) {

	@Operation(summary = "Delete", description = "Only while nobody uses it. Otherwise set `active` to false.")
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasAuthority(this.access.delete) and $CRUD_ROLE")
	open fun delete(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long) = catalog.delete(jwt.userId, id)
}
