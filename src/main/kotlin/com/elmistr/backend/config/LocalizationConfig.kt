package com.elmistr.backend.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.LocaleResolver
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver
import java.util.Locale

/** To add a language, list it here and add its messages_xx.properties file. */
@Configuration
class LocalizationConfig {

	@Bean
	fun localeResolver(): LocaleResolver = AcceptHeaderLocaleResolver().apply {
		supportedLocales = SUPPORTED
		setDefaultLocale(Locale.ENGLISH)
	}

	companion object {
		val SUPPORTED: List<Locale> = listOf(Locale.ENGLISH, Locale.of("ar"))
	}
}
