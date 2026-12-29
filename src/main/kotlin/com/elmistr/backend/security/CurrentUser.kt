package com.elmistr.backend.security

import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt

/** Whoever sent the current request, or null when nobody is signed in. */
fun currentUserId(): Long? = (SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken)?.token?.userId

val Jwt.userId: Long get() = checkNotNull(subject) { "Token has no subject" }.toLong()

const val SESSION_CLAIM = "sid"

/** The signed-in device this token belongs to. Empty for tokens issued before sessions had ids. */
val Jwt.sessionId: String get() = getClaimAsString(SESSION_CLAIM).orEmpty()
