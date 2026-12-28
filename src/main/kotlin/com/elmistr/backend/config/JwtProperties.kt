package com.elmistr.backend.config

import java.time.Duration
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("app.jwt")
class JwtProperties(
	secret: String,
	val issuer: String,
	val accessTokenTtl: Duration,
	val refreshTokenTtl: Duration,
) {
	val key: SecretKey

	init {
		val bytes = secret.toByteArray()
		require(bytes.size >= 32) { "JWT_SECRET must be at least 32 characters" }
		key = SecretKeySpec(bytes, "HmacSHA256")
	}
}
