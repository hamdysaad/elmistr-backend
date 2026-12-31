package com.elmistr.backend.controllers

import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.FoundTeacherResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PublicTeacherResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.TeacherSearchFilter
import com.elmistr.backend.services.TeacherSearchService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.DayOfWeek
import java.util.UUID

@Tag(name = "Find a teacher", description = "For parents, and for users who study themselves.")
@RestController
@RequestMapping("/api/teachers")
class TeacherSearchController(private val service: TeacherSearchService) : BaseController() {

	@Operation(
		summary = "Find teachers nearby",
		description = "The nearest first, from the point `lat` and `lng`, which are required. Only teachers who take new students and have a price for the grade of the student. " +
			"Without `childId` I am the student. `distanceKm` is from 1 to 100, and a teacher who comes to the student must also travel that far. `maxPrice` is for one session. " +
			"`days` can be repeated, and finds teachers who are free on one of them. Without a `place` those who only teach elsewhere, such as online, are left out: ask for `OTHER`, which ignores the distance. " +
			"`page` starts at 0 and `size` is at most 100.",
	)
	@GetMapping
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun find(
		@AuthenticationPrincipal jwt: Jwt,
		// Checked in the service, so that whoever may not search is told that first.
		@RequestParam(required = false) lat: Double?,
		@RequestParam(required = false) lng: Double?,
		@RequestParam(required = false) childId: UUID?,
		@RequestParam(required = false) subject: String?,
		@RequestParam(required = false) place: TeachingPlace?,
		@RequestParam(defaultValue = "3") distanceKm: Int,
		@RequestParam(required = false) maxPrice: Int?,
		@RequestParam(required = false) days: Set<DayOfWeek>?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<FoundTeacherResponse>> =
		ok(service.find(jwt.userId, lat, lng, TeacherSearchFilter(childId, subject, place, distanceKm, maxPrice, days.orEmpty()), page, size))

	@Operation(
		summary = "See a teacher",
		description = "What a teacher tells parents, with the prices for the grade of the student and the weekly times. Without `childId` I am the student. " +
			"Send `lat` and `lng` to get the distances. To book, see what the teacher offers.",
	)
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun get(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@RequestParam(required = false) childId: UUID?,
		@RequestParam(required = false) lat: Double?,
		@RequestParam(required = false) lng: Double?,
	): BaseResponse<PublicTeacherResponse> = ok(service.get(jwt.userId, id, childId, lat, lng))

	@Operation(summary = "Get the photo of a teacher", description = "The image itself. Only a photo that an admin has checked.")
	@GetMapping("/{id}/photo")
	@PreAuthorize("hasAuthority('MY_BOOKINGS_READ')")
	fun photo(@PathVariable id: UUID): ResponseEntity<ByteArray> = file(service.photo(id))
}
