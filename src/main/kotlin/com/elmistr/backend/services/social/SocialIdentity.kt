package com.elmistr.backend.services.social

import com.elmistr.backend.enums.SocialProvider
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.ServiceUnavailableException
import com.elmistr.backend.exceptions.UnauthorizedException
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

/** Who the provider says this is, after its token has been verified. */
data class SocialIdentity(
	val provider: SocialProvider,
	val providerUserId: String,
	val email: String?,
	val emailVerified: Boolean,
	val name: String?,
)

@ConfigurationProperties("app.social")
data class SocialProperties(
	val googleClientIds: List<String> = emptyList(),
	val appleClientIds: List<String> = emptyList(),
	val facebookAppId: String = "",
	val facebookAppSecret: String = "",
)

fun interface SocialTokenVerifier {
	fun verify(token: String): SocialIdentity
}

@Component
class SocialIdentityResolver(properties: SocialProperties) {
	private val verifiers: Map<SocialProvider, SocialTokenVerifier> = buildMap {
		val google = properties.googleClientIds.filter { it.isNotBlank() }
		if (google.isNotEmpty()) put(SocialProvider.GOOGLE, OidcTokenVerifier.google(google))
		val apple = properties.appleClientIds.filter { it.isNotBlank() }
		if (apple.isNotEmpty()) put(SocialProvider.APPLE, OidcTokenVerifier.apple(apple))
		if (properties.facebookAppId.isNotBlank() && properties.facebookAppSecret.isNotBlank()) {
			put(SocialProvider.FACEBOOK, FacebookTokenVerifier.create(properties.facebookAppId, properties.facebookAppSecret))
		}
	}

	fun resolve(provider: SocialProvider, token: String): SocialIdentity {
		val verifier = verifiers[provider] ?: throw BadRequestException(ErrorCode.PROVIDER_NOT_CONFIGURED)
		return verifier.verify(token)
	}
}

internal fun invalidSocialToken() = UnauthorizedException(ErrorCode.INVALID_SOCIAL_TOKEN)

internal fun providerUnavailable() =
	ServiceUnavailableException(ErrorCode.PROVIDER_UNAVAILABLE)
