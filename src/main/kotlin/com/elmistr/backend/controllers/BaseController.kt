package com.elmistr.backend.controllers

import com.elmistr.backend.responses.BaseResponse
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

	protected fun <T> ok(data: T) = BaseResponse(success = true, data = data)

	/** For an action that has nothing to send back. */
	protected fun done(action: () -> Unit): BaseResponse<Void> {
		action()
		return BaseResponse(success = true)
	}

	/** The text under [key] in messages.properties, in the caller's language. */
	protected fun message(key: String, locale: Locale): BaseResponse<Void> =
		BaseResponse(success = true, message = messages.getMessage(key, null, locale))

	protected fun file(content: FileContent): ResponseEntity<ByteArray> =
		ResponseEntity.ok().contentType(MediaType.parseMediaType(content.type)).body(content.bytes)
}
