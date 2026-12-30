package com.elmistr.backend.exceptions

import com.elmistr.backend.responses.BaseResponse
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.MessageSource
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.ServletWebRequest
import org.springframework.web.context.request.WebRequest
import org.springframework.web.servlet.LocaleResolver
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler
import tools.jackson.databind.DatabindException
import java.util.Locale

/** Every error leaves the API as a [BaseResponse], in the language the caller asked for. */
@RestControllerAdvice
class GlobalExceptionHandler(
	private val messages: MessageSource,
	private val localeResolver: LocaleResolver,
) : ResponseEntityExceptionHandler() {

	@ExceptionHandler(ApiException::class)
	fun handleApiException(ex: ApiException, request: HttpServletRequest) = respond(ex.status, ex.code, request, args = ex.args)

	@ExceptionHandler(InvalidFieldsException::class)
	fun handleInvalidFields(ex: InvalidFieldsException, request: HttpServletRequest) =
		respond(ex.status, ex.code, request, errors = ex.errors.mapValues { message(it.value, request) })

	/** Two requests can both pass the "already in use" checks; the unique constraints decide. */
	@ExceptionHandler(DataIntegrityViolationException::class)
	fun handleDataIntegrity(ex: DataIntegrityViolationException, request: HttpServletRequest): ResponseEntity<Any> {
		logger.warn("Data integrity violation", ex)
		return respond(HttpStatus.CONFLICT, ErrorCode.CONFLICT, request)
	}

	/** Also receives failures from the security filters, see LocalizedSecurityErrors. */
	@ExceptionHandler(AuthenticationException::class)
	fun handleAuthentication(ex: AuthenticationException, request: HttpServletRequest): ResponseEntity<Any> {
		val code = if (ex is InvalidBearerTokenException) ErrorCode.INVALID_ACCESS_TOKEN else ErrorCode.AUTHENTICATION_REQUIRED
		return respond(HttpStatus.UNAUTHORIZED, code, request)
	}

	@ExceptionHandler(AccessDeniedException::class)
	fun handleAccessDenied(ex: AccessDeniedException, request: HttpServletRequest) =
		respond(HttpStatus.FORBIDDEN, ErrorCode.ACCESS_DENIED, request)

	/** A bug or an outage. The details go to the log, never to the caller. */
	@ExceptionHandler(Exception::class)
	fun handleUnexpected(ex: Exception, request: HttpServletRequest): ResponseEntity<Any> {
		logger.error("Unexpected error on ${request.method} ${request.requestURI}", ex)
		return respond(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR, request)
	}

	override fun handleMethodArgumentNotValid(
		ex: MethodArgumentNotValidException,
		headers: HttpHeaders,
		status: HttpStatusCode,
		request: WebRequest,
	): ResponseEntity<Any>? {
		val servletRequest = (request as ServletWebRequest).request
		val invalid = message("validation.invalid", servletRequest)
		val errors = ex.bindingResult.fieldErrors.associate {
			// Spring's own text for a value of the wrong type is technical and only in English.
			it.field to (it.defaultMessage?.takeUnless { _ -> it.isBindingFailure } ?: invalid)
		}
		return respond(status, ErrorCode.VALIDATION_FAILED, servletRequest, errors)
	}

	/** A required field left out, or a value of the wrong type, fails while the JSON is being read. */
	override fun handleHttpMessageNotReadable(
		ex: HttpMessageNotReadableException,
		headers: HttpHeaders,
		status: HttpStatusCode,
		request: WebRequest,
	): ResponseEntity<Any>? {
		val servletRequest = (request as ServletWebRequest).request
		val field = (ex.cause as? DatabindException)?.path.orEmpty().mapNotNull { it.propertyName }.joinToString(".")
		if (field.isEmpty()) return respond(status, ErrorCode.MALFORMED_REQUEST, servletRequest)
		val errors = mapOf(field to message("validation.invalid", servletRequest))
		return respond(status, ErrorCode.VALIDATION_FAILED, servletRequest, errors)
	}

	/** All the other errors Spring MVC raises itself. */
	override fun handleExceptionInternal(
		ex: Exception,
		body: Any?,
		headers: HttpHeaders,
		statusCode: HttpStatusCode,
		request: WebRequest,
	): ResponseEntity<Any>? {
		if (statusCode.is5xxServerError) logger.error("Request failed", ex)
		val code = when (statusCode.value()) {
			400 -> ErrorCode.INVALID_PARAMETER
			404 -> ErrorCode.NOT_FOUND
			405 -> ErrorCode.METHOD_NOT_ALLOWED
			406 -> ErrorCode.NOT_ACCEPTABLE
			413 -> ErrorCode.FILE_TOO_LARGE
			415 -> ErrorCode.UNSUPPORTED_MEDIA_TYPE
			in 500..599 -> ErrorCode.INTERNAL_ERROR
			else -> ErrorCode.REQUEST_FAILED
		}
		return respond(statusCode, code, (request as ServletWebRequest).request, headers = headers)
	}

	private fun respond(
		status: HttpStatusCode,
		code: ErrorCode,
		request: HttpServletRequest,
		errors: Map<String, String> = emptyMap(),
		headers: HttpHeaders = HttpHeaders(),
		args: Array<out Any> = emptyArray(),
	): ResponseEntity<Any> = ResponseEntity.status(status)
		.headers(headers)
		.header(HttpHeaders.CONTENT_LANGUAGE, locale(request).language)
		// Fixed, so an unusual Accept header cannot turn an error into an empty response.
		.contentType(MediaType.APPLICATION_JSON)
		.body(BaseResponse<Void>(success = false, code = code, message = message(code.messageKey, request, args), errors = errors))

	/** Without [args] the text is used as it is, so only a text with `{0}` must double its apostrophes. */
	private fun message(key: String, request: HttpServletRequest, args: Array<out Any> = emptyArray()): String =
		messages.getMessage(key, args.takeIf { it.isNotEmpty() }, locale(request))

	private fun locale(request: HttpServletRequest): Locale = localeResolver.resolveLocale(request)
}
