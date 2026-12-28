package com.elmistr.backend.security

import org.springframework.security.oauth2.jwt.Jwt

val Jwt.userId: Long get() = checkNotNull(subject) { "Token has no subject" }.toLong()
