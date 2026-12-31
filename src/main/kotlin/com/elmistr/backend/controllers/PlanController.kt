package com.elmistr.backend.controllers

import org.springframework.web.bind.annotation.RequestParam
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SubscriptionState
import com.elmistr.backend.responses.SubscriptionResponse
import com.elmistr.backend.services.SubscriptionService
import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.requests.GivePlanRequest
import com.elmistr.backend.requests.PlanLimitsRequest
import com.elmistr.backend.requests.UpdatePlanRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.PlanSettingsResponse
import com.elmistr.backend.responses.TeacherPlanDetailsResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.PlanService
import com.elmistr.backend.services.UserService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Tag(name = "Plans", description = "For admins: what the plans of teachers allow and cost, and which one a teacher has.")
@RestController
@RequestMapping("/api")
class PlanController(private val plans: PlanService, private val subscriptions: SubscriptionService, private val users: UserService) : BaseController() {

	@Operation(summary = "List the plans, and whether their limits are on")
	@GetMapping("/plans")
	@PreAuthorize("hasAuthority('PLAN_READ')")
	fun settings(): BaseResponse<PlanSettingsResponse> = ok(plans.settings())

	@Operation(summary = "Switch the limits of all plans on or off", description = "While they are off, every teacher can do everything. When they are switched on they count at once, for every teacher.")
	@PutMapping("/plans/limits")
	@PreAuthorize("hasAuthority('PLAN_UPDATE')")
	fun setLimitsOn(@Valid @RequestBody request: PlanLimitsRequest): BaseResponse<PlanSettingsResponse> = ok(plans.setLimitsOn(request.active))

	@Operation(
		summary = "Change the limit and prices of a plan",
		description = "Each plan must allow more students than the one before it. `maxStudents` is null only for `MAX`, and `FREE` costs nothing. The limit also changes for teachers who have the plan now.",
	)
	@PutMapping("/plans/{code}")
	@PreAuthorize("hasAuthority('PLAN_UPDATE')")
	fun update(@PathVariable code: PlanCode, @Valid @RequestBody request: UpdatePlanRequest): BaseResponse<PlanSettingsResponse> = ok(plans.update(code, request))

	@Operation(
		summary = "List the plans of all teachers",
		description = "`search` matches part of the name of the teacher. `ENDING` are plans in their last 7 days, `ENDED` those in the 7 days to renew, and `EXPIRED` those that ended earlier. `FREE` are teachers who never had another plan. `plan` also finds plans that ended. `page` starts at 0 and `size` is at most 100. Sort by `name`.",
	)
	@GetMapping("/subscriptions")
	@PreAuthorize("hasAuthority('PLAN_READ')")
	fun subscriptions(
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) plan: PlanCode?,
		@RequestParam(required = false) state: SubscriptionState?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@RequestParam(required = false) sort: String?,
	): BaseResponse<PageResponse<SubscriptionResponse>> = ok(subscriptions.list(search, plan, state, page, size, sort))

	@Operation(summary = "Get the plan of a teacher, with the ones before it")
	@GetMapping("/users/{userId}/plan")
	@PreAuthorize("hasAuthority('PLAN_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID): BaseResponse<TeacherPlanDetailsResponse> =
		ok(plans.details(users.requireTeacher(jwt.userId, userId)))

	@Operation(
		summary = "Give a teacher a plan",
		description = "It starts today and replaces the one they have. `MONTH` is for a month, and `SEASON` until the last day of the teacher's own season. " +
			"The plan they already have is made longer. Another plan for the same period ends on the same day as the old one.",
	)
	@PostMapping("/users/{userId}/plan")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('PLAN_UPDATE')")
	fun give(@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @Valid @RequestBody request: GivePlanRequest): BaseResponse<TeacherPlanDetailsResponse> =
		ok(plans.give(users.requireTeacher(jwt.userId, userId), request))

	@Operation(
		summary = "Renew the plan of a teacher that has ended, for cash",
		description = "Send it only after you received the money. It gives `renewal` of `GET /api/users/{userId}/plan`: the last plan again from today, for the price of now. " +
			"The payment is saved with who received it, and the teacher sees it among their receipts. It is refused while there is a plan.",
	)
	@PostMapping("/users/{userId}/plan/renewal")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('PLAN_UPDATE')")
	fun renew(@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID): BaseResponse<TeacherPlanDetailsResponse> =
		ok(plans.renew(users.requireTeacher(jwt.userId, userId)))

	@Operation(summary = "End the plan of a teacher now", description = "They are then on the free plan, and have 7 days in which everything but adding students still works.")
	@DeleteMapping("/users/{userId}/plan")
	@PreAuthorize("hasAuthority('PLAN_UPDATE')")
	fun stop(@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID): BaseResponse<TeacherPlanDetailsResponse> =
		ok(plans.stop(users.requireTeacher(jwt.userId, userId)))
}
