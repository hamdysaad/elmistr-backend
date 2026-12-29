package com.elmistr.backend.controllers

import com.elmistr.backend.enums.Permission
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.CatalogOption
import com.elmistr.backend.services.GradeService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import java.util.Locale
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Grades", description = CATALOG_SORT)
@RestController
@RequestMapping("/api/grades")
class GradeController(private val grades: GradeService) : CatalogController(grades) {
	override val access = CrudAccess(Permission.GRADE_READ, Permission.GRADE_CREATE, Permission.GRADE_UPDATE, Permission.GRADE_DELETE)

	@Operation(summary = "List the grades to choose from", description = "For anyone signed in: all of them, in order and in the language of the caller. Send `code` wherever a request needs a grade. Offer only those with `active` true.")
	@GetMapping("/options")
	@PreAuthorize("isAuthenticated()")
	fun options(@Parameter(hidden = true) locale: Locale): BaseResponse<List<CatalogOption>> = ok(grades.options(locale.language))
}
