package com.elmistr.backend.responses

/** [tokens] is null when the account must be approved before it can sign in. */
data class AuthResponse(val user: UserResponse, val tokens: TokenResponse?)
