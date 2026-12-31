package com.elmistr.backend.controllers

import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.MapSettingsResponse
import com.elmistr.backend.responses.TeacherLocationResponse
import com.elmistr.backend.services.TeacherSearchService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Teachers on the map", description = "For admins.")
@RestController
@RequestMapping("/api/teacher-locations")
class TeacherLocationController(
	private val service: TeacherSearchService,
	@Value("\${app.maps.google-key:}") private val googleMapsKey: String,
) : BaseController() {

	@Operation(
		summary = "List where all teachers are",
		description = "In order of their names, also those whom parents cannot find, and those without a location. The points of homes are the real ones. " +
			"`search` matches part of the name. Not in pages, because a map shows all of them.",
	)
	@GetMapping
	@PreAuthorize("hasAuthority('USER_READ')")
	fun list(
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) status: UserStatus?,
		@RequestParam(required = false) subject: String?,
		@RequestParam(required = false) grade: String?,
	): BaseResponse<List<TeacherLocationResponse>> = ok(service.locations(search, status, subject, grade))

	@Operation(
		summary = "Get the settings of the map",
		description = "The key of Google Maps for browsers. Google shows it to everyone who opens the map, so it must be restricted to the websites of the dashboard.",
	)
	@GetMapping("/map-settings")
	@PreAuthorize("hasAuthority('USER_READ')")
	fun settings(): BaseResponse<MapSettingsResponse> = ok(MapSettingsResponse(googleMapsKey.trim().ifEmpty { null }))
}
