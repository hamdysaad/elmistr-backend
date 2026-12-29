package com.elmistr.backend.responses

import com.elmistr.backend.entities.CatalogEntry
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

data class CatalogEntryResponse(
	val id: UUID,
	val code: String,
	val nameEn: String,
	val nameAr: String,
	val sortOrder: Int,
	val active: Boolean,
	val createdAt: Instant?,
	val updatedAt: Instant?,
)

/** For the apps. */
data class CatalogOption(
	val code: String,
	@field:Schema(description = "In the language of the request")
	val name: String,
	@field:Schema(description = "When false, show it where it is already used but do not offer it")
	val active: Boolean,
)

fun CatalogEntry.toResponse() = CatalogEntryResponse(requireId(), code, nameEn, nameAr, sortOrder, active, createdAt, updatedAt)
