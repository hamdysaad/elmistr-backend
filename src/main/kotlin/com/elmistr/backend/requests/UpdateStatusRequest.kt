package com.elmistr.backend.requests

import com.elmistr.backend.enums.UserStatus

data class UpdateStatusRequest(val status: UserStatus)
