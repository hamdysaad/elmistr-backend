package com.elmistr.backend.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.net.http.HttpClient
import java.time.Duration

/** For calls to other services. The timeouts stop a slow service from tying up our threads. */
@Configuration
class HttpClientConfig {

	/** Not the older `HttpURLConnection`, which loses the explanation in an answer with status 401. */
	@Bean
	fun restClient(): RestClient = RestClient.builder()
		.requestFactory(
			JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()).apply {
				setReadTimeout(Duration.ofSeconds(10))
			},
		)
		.build()
}
