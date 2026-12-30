package com.elmistr.backend.exceptions

import org.springframework.http.HttpStatus

/**
 * An expected failure. [GlobalExceptionHandler] turns it into a response in the caller's language. [args] fill the
 * `{0}`, `{1}` and so on in its text.
 */
abstract class ApiException(val status: HttpStatus, val code: ErrorCode, vararg val args: Any) : RuntimeException(code.name)

class BadRequestException(code: ErrorCode) : ApiException(HttpStatus.BAD_REQUEST, code)

class UnauthorizedException(code: ErrorCode) : ApiException(HttpStatus.UNAUTHORIZED, code)

class ForbiddenException(code: ErrorCode) : ApiException(HttpStatus.FORBIDDEN, code)

class NotFoundException(code: ErrorCode) : ApiException(HttpStatus.NOT_FOUND, code)

class ConflictException(code: ErrorCode, vararg args: Any) : ApiException(HttpStatus.CONFLICT, code, *args)

class ServiceUnavailableException(code: ErrorCode) : ApiException(HttpStatus.SERVICE_UNAVAILABLE, code)
class TooManyRequestsException(code: ErrorCode) : ApiException(HttpStatus.TOO_MANY_REQUESTS, code)

class FileTooLargeException : ApiException(HttpStatus.CONTENT_TOO_LARGE, ErrorCode.FILE_TOO_LARGE)

/** For fields that only a service can check. [errors] has the name of each field and the key of its text. */
class InvalidFieldsException(val errors: Map<String, String>) : ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED)
