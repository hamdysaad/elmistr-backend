package com.elmistr.backend.exceptions

import org.springframework.http.HttpStatus

/** An expected failure. [GlobalExceptionHandler] turns it into a response in the caller's language. */
abstract class ApiException(val status: HttpStatus, val code: ErrorCode) : RuntimeException(code.name)

class BadRequestException(code: ErrorCode) : ApiException(HttpStatus.BAD_REQUEST, code)

class UnauthorizedException(code: ErrorCode) : ApiException(HttpStatus.UNAUTHORIZED, code)

class ForbiddenException(code: ErrorCode) : ApiException(HttpStatus.FORBIDDEN, code)

class NotFoundException(code: ErrorCode) : ApiException(HttpStatus.NOT_FOUND, code)

class ConflictException(code: ErrorCode) : ApiException(HttpStatus.CONFLICT, code)

class ServiceUnavailableException(code: ErrorCode) : ApiException(HttpStatus.SERVICE_UNAVAILABLE, code)
