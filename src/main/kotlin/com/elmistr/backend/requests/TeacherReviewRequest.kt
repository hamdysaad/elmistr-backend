package com.elmistr.backend.requests

import com.elmistr.backend.enums.TeachingPlace
import jakarta.validation.constraints.NotEmpty

data class TeacherReviewRequest(@field:NotEmpty(message = "{validation.required}") val places: Set<TeachingPlace>)
