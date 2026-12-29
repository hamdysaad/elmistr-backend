package com.elmistr.backend.requests

import com.elmistr.backend.common.ValidPassword

data class SetPasswordRequest(@field:ValidPassword val password: String)
