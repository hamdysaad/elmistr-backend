package com.elmistr.backend.responses

import com.elmistr.backend.entities.TeacherFile
import com.elmistr.backend.enums.TeacherFileKind
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant

data class TeacherFileResponse(
	val id: Long,
	val kind: TeacherFileKind,
	val contentType: String,
	val sizeBytes: Long,
	val uploadedAt: Instant,
	@field:Schema(description = "When an admin checked it. Null while it waits")
	val checkedAt: Instant?,
)

fun TeacherFile.toResponse() = TeacherFileResponse(requireId(), kind, contentType, sizeBytes, uploadedAt, checkedAt)
