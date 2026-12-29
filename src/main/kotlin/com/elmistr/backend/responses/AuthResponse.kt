package com.elmistr.backend.responses

/** A teacher with status `PENDING_APPROVAL` can sign in, but users cannot find them yet. */
data class AuthResponse(val user: UserResponse, val tokens: TokenResponse)
