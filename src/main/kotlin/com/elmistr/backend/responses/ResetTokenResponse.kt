package com.elmistr.backend.responses

data class ResetTokenResponse(val resetToken: String, val expiresInSeconds: Long)
