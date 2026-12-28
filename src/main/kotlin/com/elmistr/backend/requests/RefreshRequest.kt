package com.elmistr.backend.requests

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class RefreshRequest(@field:NotBlank(message = "{validation.required}") @field:Size(max = 200, message = "{validation.max}") val refreshToken: String)
