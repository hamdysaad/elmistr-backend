package com.elmistr.backend.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.time.Duration

/** For calls to other services. The timeouts stop a slow service from tying up our threads. */
@Configuration
class HttpClientConfig {

	@Bean
	fun restClient(): RestClient = RestClient.builder()
		.requestFactory(
			SimpleClientHttpRequestFactory().apply {
				setConnectTimeout(Duration.ofSeconds(5))
				setReadTimeout(Duration.ofSeconds(10))
			},
		)
		.build()
}
