package com.elmistr.backend.requests

import com.elmistr.backend.enums.Permission

data class UpdateRolePermissionsRequest(val permissions: Set<Permission>)
