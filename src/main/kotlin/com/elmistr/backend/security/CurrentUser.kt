package com.elmistr.backend.security

import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException
import java.util.UUID

/** Whoever sent the current request, or null when nobody is signed in. */
fun currentUserId(): UUID? = (SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken)?.token?.userId

/** Tokens from before ids were UUIDs are refused, and the apps then refresh theirs. */
val Jwt.userId: UUID get() = try {
	UUID.fromString(checkNotNull(subject) { "Token has no subject" })
} catch (_: IllegalArgumentException) {
	throw InvalidBearerTokenException("The subject is not a user id")
}

const val SESSION_CLAIM = "sid"

/** The signed-in device this token belongs to. Empty for tokens issued before sessions had ids. */
val Jwt.sessionId: String get() = getClaimAsString(SESSION_CLAIM).orEmpty()
