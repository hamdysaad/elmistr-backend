package com.elmistr.backend.requests

import com.elmistr.backend.enums.RoleName
import jakarta.validation.constraints.NotEmpty

data class UpdateRolesRequest(@field:NotEmpty(message = "{validation.required}") val roles: Set<RoleName>)
