package com.elmistr.backend.requests

import jakarta.validation.constraints.NotEmpty

/** Codes. Both lists replace what the teacher has. */
data class UpdateTeachingRequest(
	@field:NotEmpty(message = "{validation.required}")
	val subjects: Set<String>,
	/** May be empty, for a teacher who has not chosen their grades yet. */
	val grades: Set<String>,
)
