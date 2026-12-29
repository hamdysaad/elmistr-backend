package com.elmistr.backend.controllers

import com.elmistr.backend.enums.Permission
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.CatalogOption
import com.elmistr.backend.services.SubjectService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import java.util.Locale
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Subjects", description = CATALOG_SORT)
@RestController
@RequestMapping("/api/subjects")
class SubjectController(private val subjects: SubjectService) : CatalogController(subjects) {
	override val access = CrudAccess(Permission.SUBJECT_READ, Permission.SUBJECT_CREATE, Permission.SUBJECT_UPDATE, Permission.SUBJECT_DELETE)

	@Operation(summary = "List the subjects to choose from", description = "Needs no token, because teachers choose subjects while signing up. All of them, in order and in the language of the caller. Send `code` wherever a request needs a subject. Offer only those with `active` true.")
	@SecurityRequirements
	@GetMapping("/options")
	@PreAuthorize("permitAll()")
	fun options(@Parameter(hidden = true) locale: Locale): BaseResponse<List<CatalogOption>> = ok(subjects.options(locale.language))
}
