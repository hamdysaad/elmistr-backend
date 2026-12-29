package com.elmistr.backend.config

import com.elmistr.backend.controllers.CrudController
import org.springframework.core.annotation.AnnotatedElementUtils
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.method.HandlerMethod

private val PERMISSION = Regex("hasAuthority\\('([A-Z_]+)'\\)")
private val CRUD_PERMISSION = Regex("hasAuthority\\(this\\.access\\.([a-z]+)\\)")

/** The permissions an endpoint needs, read from its `@PreAuthorize`. All of them are needed. */
fun HandlerMethod.requiredPermissions(): List<String> {
	val rule = (AnnotatedElementUtils.findMergedAnnotation(method, PreAuthorize::class.java)
		?: AnnotatedElementUtils.findMergedAnnotation(method.declaringClass, PreAuthorize::class.java))?.value.orEmpty()
	val inherited = CRUD_PERMISSION.find(rule)?.let { found ->
		val access = (createWithResolvedBean().bean as CrudController<*, *, *, *>).access
		when (found.groupValues[1]) {
			"read" -> access.read
			"create" -> access.create
			"update" -> access.update
			else -> access.delete
		}
	}
	return listOfNotNull(inherited) + PERMISSION.findAll(rule).map { it.groupValues[1] }
}
