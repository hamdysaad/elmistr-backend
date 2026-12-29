package com.elmistr.backend.controllers

import com.elmistr.backend.responses.MessageResponse
import com.elmistr.backend.services.files.FileContent
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.MessageSource
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import java.util.Locale

abstract class BaseController {
	/** Set by Spring, so controllers do not all have to pass it on. */
	@Autowired
	private lateinit var messages: MessageSource

	/** The text under [key] in messages.properties, in the caller's language. */
	protected fun message(key: String, locale: Locale) = MessageResponse(messages.getMessage(key, null, locale))

	protected fun file(content: FileContent): ResponseEntity<ByteArray> =
		ResponseEntity.ok().contentType(MediaType.parseMediaType(content.type)).body(content.bytes)
}
