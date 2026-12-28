package com.elmistr.backend.responses

data class TokenResponse(
	val accessToken: String,
	val refreshToken: String,
	val expiresInSeconds: Long,
	val tokenType: String = "Bearer",
)
