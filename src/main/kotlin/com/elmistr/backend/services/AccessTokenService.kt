package com.elmistr.backend.services

import com.elmistr.backend.config.JwtProperties
import java.time.Instant
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.stereotype.Service

@Service
class AccessTokenService(private val encoder: JwtEncoder, private val properties: JwtProperties) {
	val ttlSeconds: Long get() = properties.accessTokenTtl.toSeconds()

	fun issue(userId: Long): String {
		val now = Instant.now()
		val claims = JwtClaimsSet.builder()
			.issuer(properties.issuer)
			.subject(userId.toString())
			.issuedAt(now)
			.expiresAt(now + properties.accessTokenTtl)
			.build()
		return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).tokenValue
	}
}
