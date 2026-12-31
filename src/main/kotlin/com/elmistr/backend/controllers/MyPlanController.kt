package com.elmistr.backend.controllers

import com.elmistr.backend.requests.KeepGroupsRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.PlanChoiceResponse
import com.elmistr.backend.responses.TeacherPlanResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.PlanService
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

@Tag(name = "My plan", description = "How many students a teacher can have in their own groups. An admin gives one. Paying in the app stores is not possible yet.")
@RestController
@RequestMapping("/api/me/teacher")
class MyPlanController(private val plans: PlanService) : BaseController() {

	@Operation(summary = "Get my plan", description = "With how many students I have, and which of my groups are open. While `limitsOn` is false nothing is refused. " +
		"In the 7 days after a plan (`ended`) only adding students is refused.")
	@GetMapping("/plan")
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt): BaseResponse<TeacherPlanResponse> = ok(plans.of(jwt.userId))

	@Operation(summary = "List the plans I can choose", description = "From the smallest to the biggest, with what is left to pay for each.")
	@GetMapping("/plans")
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun choices(@AuthenticationPrincipal jwt: Jwt): BaseResponse<List<PlanChoiceResponse>> = ok(plans.choices(jwt.userId))

	@Operation(
		summary = "Choose which groups to keep after my plan ended",
		description = "Only while `canChooseGroups` is true. The groups left out finish the sessions that are paid, and can then only be read until I have a bigger plan. " +
			"Until `renewUntil` the choice can be changed, and does not count yet.",
	)
	@PutMapping("/plan/groups")
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun keep(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: KeepGroupsRequest): BaseResponse<TeacherPlanResponse> =
		ok(plans.keep(jwt.userId, request.groupIds))
}
