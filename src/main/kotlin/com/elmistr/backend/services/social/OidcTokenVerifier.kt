package com.elmistr.backend.services.social

import com.elmistr.backend.enums.SocialProvider
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtClaimValidator
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder

/** Verifies Google and Apple ID tokens: signature, expiry, issuer, and that the token was issued to our app. */
class OidcTokenVerifier(
	private val provider: SocialProvider,
	private val decoder: NimbusJwtDecoder,
	issuers: Set<String>,
	clientIds: Collection<String>,
) : SocialTokenVerifier {

	init {
		decoder.setJwtValidator(
			DelegatingOAuth2TokenValidator(
				JwtValidators.createDefault(),
				JwtClaimValidator<Any>("iss") { claim: Any? -> claim?.toString() in issuers },
				// Without this, a token issued to any other app would be accepted here.
				JwtClaimValidator<Collection<String>>("aud") { audience: Collection<String>? -> audience.orEmpty().any { it in clientIds } },
				JwtClaimValidator<Any>("exp") { claim: Any? -> claim != null },
			),
		)
	}

	override fun verify(token: String): SocialIdentity {
		val jwt = try {
			decoder.decode(token)
		} catch (_: BadJwtException) {
			throw invalidSocialToken()
		} catch (_: JwtException) {
			// Any other failure means the provider's public keys could not be fetched.
			throw providerUnavailable()
		}
		return SocialIdentity(
			provider = provider,
			providerUserId = jwt.subject ?: throw invalidSocialToken(),
			email = jwt.getClaimAsString("email"),
			emailVerified = jwt.isEmailVerified(),
			name = jwt.getClaimAsString("name"),
		)
	}

	/** Apple may send this as the string "true". */
	private fun Jwt.isEmailVerified(): Boolean = claims["email_verified"]?.toString().toBoolean()

	companion object {
		fun google(clientIds: Collection<String>) = OidcTokenVerifier(
			SocialProvider.GOOGLE,
			NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs").build(),
			setOf("https://accounts.google.com", "accounts.google.com"),
			clientIds,
		)

		fun apple(clientIds: Collection<String>) = OidcTokenVerifier(
			SocialProvider.APPLE,
			NimbusJwtDecoder.withJwkSetUri("https://appleid.apple.com/auth/keys").build(),
			setOf("https://appleid.apple.com"),
			clientIds,
		)
	}
}
