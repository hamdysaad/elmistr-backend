package com.elmistr.backend.security

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerExceptionResolver

/** Security filters run before the controllers, so their errors are handed to GlobalExceptionHandler here. */
@Component
class LocalizedSecurityErrors(
	@param:Qualifier("handlerExceptionResolver") private val resolver: HandlerExceptionResolver,
) : AuthenticationEntryPoint, AccessDeniedHandler {
	private val bearer = BearerTokenAuthenticationEntryPoint()

	override fun commence(request: HttpServletRequest, response: HttpServletResponse, ex: AuthenticationException) {
		bearer.commence(request, response, ex) // Sets the standard WWW-Authenticate header.
		resolver.resolveException(request, response, null, ex)
	}

	override fun handle(request: HttpServletRequest, response: HttpServletResponse, ex: AccessDeniedException) {
		resolver.resolveException(request, response, null, ex)
	}
}
