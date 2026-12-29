package com.elmistr.backend.requests

import jakarta.validation.constraints.NotEmpty

data class UpdateSubjectsRequest(@field:NotEmpty(message = "{validation.required}") val subjects: Set<String>)
