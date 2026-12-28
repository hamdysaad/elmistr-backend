package com.elmistr.backend.services.social

import com.elmistr.backend.enums.SocialProvider
import java.time.Duration
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.body

/** Facebook access tokens are opaque, so Facebook is asked whether the token is valid and issued to our app. */
class FacebookTokenVerifier(
	private val http: RestClient,
	private val appId: String,
	private val appSecret: String,
) : SocialTokenVerifier {

	override fun verify(token: String): SocialIdentity = try {
		val check = http.get()
			.uri("/debug_token?input_token={token}&access_token={app}", token, "$appId|$appSecret")
			.retrieve().body<DebugTokenResponse>()?.data
		if (check == null || !check.is_valid || check.app_id != appId || check.user_id == null) throw invalidSocialToken()

		val profile = http.get()
			.uri("/me?fields=id,name,email")
			.headers { it.setBearerAuth(token) }
			.retrieve().body<Profile>()
		if (profile == null || profile.id != check.user_id) throw invalidSocialToken()

		// Facebook does not say whether an email is verified, so it is treated as unverified.
		SocialIdentity(SocialProvider.FACEBOOK, profile.id, profile.email, emailVerified = false, name = profile.name)
	} catch (_: HttpClientErrorException) {
		throw invalidSocialToken()
	} catch (_: RestClientException) {
		throw providerUnavailable()
	}

	@Suppress("PropertyName")
	data class DebugToken(val is_valid: Boolean = false, val app_id: String? = null, val user_id: String? = null)
	data class DebugTokenResponse(val data: DebugToken?)
	data class Profile(val id: String, val name: String?, val email: String?)

	companion object {
		fun create(appId: String, appSecret: String): FacebookTokenVerifier {
			val requests = SimpleClientHttpRequestFactory().apply {
				setConnectTimeout(Duration.ofSeconds(5))
				setReadTimeout(Duration.ofSeconds(5))
			}
			val http = RestClient.builder().baseUrl("https://graph.facebook.com").requestFactory(requests).build()
			return FacebookTokenVerifier(http, appId, appSecret)
		}
	}
}
