package com.elmistr.backend.responses

import com.elmistr.backend.entities.Center
import java.time.Instant
import com.elmistr.backend.entities.CenterMedia
import com.elmistr.backend.enums.CenterMediaKind
import java.util.UUID

data class CenterResponse(
	val id: UUID,
	val name: String,
	val address: String?,
	val lat: Double?,
	val lng: Double?,
	val active: Boolean,
	val teacherCount: Long,
	/** Users and children who learn here. For a center that asks about itself, also those who only come for a group. */
	val studentCount: Long,
	val media: List<CenterMediaResponse>,
	val createdAt: Instant?,
	val updatedAt: Instant?,
)

/** A center as teachers and users see it. */
data class CenterOption(
	val id: UUID,
	val name: String,
	val address: String?,
	val lat: Double?,
	val lng: Double?,
	val active: Boolean,
	val media: List<CenterMediaResponse>,
)

/** The file itself is at `/api/centers/{centerId}/media/{id}`. */
data class CenterMediaResponse(val id: UUID, val kind: CenterMediaKind, val contentType: String, val sizeBytes: Long, val uploadedAt: Instant)

fun CenterMedia.toResponse() = CenterMediaResponse(requireId(), kind, contentType, sizeBytes, uploadedAt)

fun Center.toResponse() = CenterResponse(
	requireId(), name, address, lat, lng, active, teacherCount, studentCount, media.map { it.toResponse() }, createdAt, updatedAt,
)

fun Center.toOption() = CenterOption(requireId(), name, address, lat, lng, active, media.map { it.toResponse() })
