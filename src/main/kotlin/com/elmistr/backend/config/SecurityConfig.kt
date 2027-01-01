package com.elmistr.backend.config

import com.elmistr.backend.security.LocalizedSecurityErrors
import com.elmistr.backend.security.UserAuthenticationConverter
import com.nimbusds.jose.jwk.source.ImmutableSecret
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.factory.PasswordEncoderFactories
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import org.springframework.security.web.SecurityFilterChain

@Configuration
@EnableMethodSecurity
class SecurityConfig {

	@Bean
	fun securityFilterChain(
		http: HttpSecurity,
		userAuthentication: UserAuthenticationConverter,
		errors: LocalizedSecurityErrors,
	): SecurityFilterChain = http
		// Tokens are sent in a header, never in a cookie, so there is nothing for CSRF to abuse.
		.csrf { it.disable() }
		.sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
		.authorizeHttpRequests {
			it.requestMatchers(HttpMethod.POST, "/api/auth/**").permitAll()
			it.requestMatchers(HttpMethod.GET, "/api/auth/codes/channels").permitAll()
				.requestMatchers(HttpMethod.GET, "/api/subjects/options", "/api/app-config").permitAll()
				// Signed by the gateway instead.
				.requestMatchers(HttpMethod.POST, "/api/payments/callbacks/*").permitAll()
				// Has a key in its address instead.
				.requestMatchers(HttpMethod.POST, "/api/store-notifications/*/*").permitAll()
				.requestMatchers(HttpMethod.GET, "/actuator/health/**").permitAll()
				.requestMatchers(HttpMethod.GET, "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
				.requestMatchers("/error").permitAll()
				.anyRequest().authenticated()
		}
		.oauth2ResourceServer { server ->
			server.jwt { it.jwtAuthenticationConverter(userAuthentication) }
			server.authenticationEntryPoint(errors).accessDeniedHandler(errors)
		}
		.exceptionHandling { it.authenticationEntryPoint(errors).accessDeniedHandler(errors) }
		.build()

	@Bean
	fun passwordEncoder(): PasswordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder()

	@Bean
	fun jwtEncoder(properties: JwtProperties): JwtEncoder = NimbusJwtEncoder(ImmutableSecret(properties.key))

	@Bean
	fun jwtDecoder(properties: JwtProperties): JwtDecoder =
		NimbusJwtDecoder.withSecretKey(properties.key).macAlgorithm(MacAlgorithm.HS256).build().apply {
			setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.issuer))
		}
}
