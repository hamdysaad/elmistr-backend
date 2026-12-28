package com.elmistr.backend.services.social

import com.elmistr.backend.enums.SocialProvider
import com.elmistr.backend.exceptions.ApiException
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPublicKey
import java.time.Instant
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withServerError
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient

class SocialTokenVerifierTests {
	private val keys = newKeys()
	private val oidc = OidcTokenVerifier(
		SocialProvider.APPLE,
		NimbusJwtDecoder.withPublicKey(keys.public as RSAPublicKey).build(),
		setOf("https://issuer.test"),
		listOf("our-app"),
	)

	private fun newKeys(): KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

	private fun token(
		issuer: String = "https://issuer.test",
		audience: String = "our-app",
		expires: Instant? = Instant.now().plusSeconds(300),
		signedBy: KeyPair = keys,
	): String {
		val claims = JWTClaimsSet.Builder().issuer(issuer).audience(audience).subject("person-1")
			.claim("email", "a@b.test").claim("email_verified", "true")
			.expirationTime(expires?.let(Date::from)).build()
		return SignedJWT(JWSHeader(JWSAlgorithm.RS256), claims).apply { sign(RSASSASigner(signedBy.private)) }.serialize()
	}

	private fun assertCode(code: String, block: () -> Unit) = assertEquals(code, assertFailsWith<ApiException> { block() }.code.name)

	@Test
	fun `accepts a valid ID token`() {
		val identity = oidc.verify(token())
		assertEquals("person-1", identity.providerUserId)
		assertTrue(identity.emailVerified)
	}

	@Test
	fun `rejects ID tokens that are not for us, expired or forged`() {
		listOf(
			token(audience = "another-app"),
			token(issuer = "https://evil.test"),
			token(expires = Instant.now().minusSeconds(3600)),
			token(expires = null),
			token(signedBy = newKeys()),
			"not-a-jwt",
		).forEach { bad -> assertCode("INVALID_SOCIAL_TOKEN") { oidc.verify(bad) } }
	}

	private fun facebook(setUp: MockRestServiceServer.() -> Unit): FacebookTokenVerifier {
		val builder = RestClient.builder().baseUrl("https://graph.test")
		MockRestServiceServer.bindTo(builder).build().setUp()
		return FacebookTokenVerifier(builder.build(), "our-app", "secret")
	}

	private fun MockRestServiceServer.debugToken(appId: String, valid: Boolean = true) {
		expect(requestTo(containsString("/debug_token"))).andRespond(
			withSuccess("""{"data":{"is_valid":$valid,"app_id":"$appId","user_id":"7","extra":1}}""", MediaType.APPLICATION_JSON),
		)
	}

	@Test
	fun `accepts a valid Facebook token but does not trust its email`() {
		val identity = facebook {
			debugToken("our-app")
			expect(requestTo(containsString("/me"))).andRespond(
				withSuccess("""{"id":"7","name":"Mona","email":"m@b.test"}""", MediaType.APPLICATION_JSON),
			)
		}.verify("t")
		assertEquals("7", identity.providerUserId)
		assertFalse(identity.emailVerified)
	}

	@Test
	fun `rejects Facebook tokens that are not for us or not valid`() {
		assertCode("INVALID_SOCIAL_TOKEN") { facebook { debugToken("another-app") }.verify("t") }
		assertCode("INVALID_SOCIAL_TOKEN") { facebook { debugToken("our-app", valid = false) }.verify("t") }
		assertCode("PROVIDER_UNAVAILABLE") {
			facebook { expect(requestTo(containsString("/debug_token"))).andRespond(withServerError()) }.verify("t")
		}
	}
}
