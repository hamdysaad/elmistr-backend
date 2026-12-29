package com.elmistr.backend.config

import com.elmistr.backend.responses.ErrorResponse
import io.swagger.v3.core.converter.ModelConverters
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.media.Content
import io.swagger.v3.oas.models.media.MediaType
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.oas.models.media.StringSchema
import io.swagger.v3.oas.models.parameters.HeaderParameter
import io.swagger.v3.oas.models.responses.ApiResponse
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import org.springdoc.core.customizers.GlobalOpenApiCustomizer
import org.springdoc.core.customizers.GlobalOperationCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Swagger UI is at /swagger-ui.html and the OpenAPI document at /v3/api-docs. */
@Configuration
class OpenApiConfig {

	@Bean
	fun openApi(): OpenAPI = OpenAPI()
		.info(
			Info().title("Elmistr API").version("v1")
				.description("The apps and the dashboard use the same endpoints. Sign in with `POST /api/auth/login`, then paste the access token under **Authorize**."),
		)
		.components(
			Components().addSecuritySchemes(
				BEARER, SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"),
			),
		)
		.addSecurityItem(SecurityRequirement().addList(BEARER))

	@Bean
	fun errorSchema() = GlobalOpenApiCustomizer { api ->
		ModelConverters.getInstance(true).readAll(ErrorResponse::class.java).forEach { (name, schema) ->
			api.components.addSchemas(name, schema)
		}
	}

	/** Every endpoint says which permissions it needs, accepts a language and can fail in the same way. */
	@Bean
	fun commonOperationDocs() = GlobalOperationCustomizer { operation, handler ->
		val needed = handler.requiredPermissions().joinToString(" and ") { "`$it`" }
		if (needed.isNotEmpty()) operation.description = listOfNotNull(operation.description, "Needs $needed.").joinToString(" ")
		operation.addParametersItem(
			HeaderParameter().name("Accept-Language").description("Language of messages").required(false)
				.schema(StringSchema().apply {
					LocalizationConfig.SUPPORTED.forEach { addEnumItem(it.language) }
					setDefault("en")
				}),
		)
		operation.responses.addApiResponse(
			"default",
			ApiResponse().description("Error").content(
				Content().addMediaType(
					"application/json",
					MediaType().schema(Schema<Any>().`$ref`("#/components/schemas/ErrorResponse")),
				),
			),
		)
		operation
	}

	private companion object {
		const val BEARER = "bearerAuth"
	}
}
