package com.elmistr.backend.controllers

import com.elmistr.backend.requests.PlacesAndPricesRequest
import com.elmistr.backend.responses.PlacesAndPricesResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.PlacesAndPricesService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Teacher places and prices")
@RestController
@RequestMapping("/api/me/teacher/places-and-prices")
class PlacesAndPricesController(private val service: PlacesAndPricesService) : BaseController() {

	@Operation(summary = "Get where I teach and my prices")
	@GetMapping
	@PreAuthorize("hasRole('TEACHER') and hasAuthority('MY_TEACHING_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt): PlacesAndPricesResponse = service.get(jwt.userId)

	@Operation(
		summary = "Save where I teach and my prices",
		description = "Send the whole screen: a place or price left out is removed, and so are the prices of a removed place. " +
			"Prices are whole EGP for one session, one row for each grade and place, only for grades in the teacher profile. Works while the account is under review.",
	)
	@PutMapping
	@PreAuthorize("hasRole('TEACHER') and hasAuthority('MY_TEACHING_UPDATE')")
	fun replace(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: PlacesAndPricesRequest): PlacesAndPricesResponse =
		service.replace(jwt.userId, request)
}
