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
import com.elmistr.backend.requests.ConfirmPurchaseRequest
import com.elmistr.backend.responses.BuyingResponse
import com.elmistr.backend.responses.ConfirmedPurchaseResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PlanPaymentResponse
import com.elmistr.backend.services.StorePurchaseService
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam

@Tag(name = "My plan", description = "How many students a teacher can have in their own groups. It is bought in Google Play or the App Store, or given by an admin.")
@RestController
@RequestMapping("/api/me/teacher")
class MyPlanController(private val plans: PlanService, private val purchases: StorePurchaseService) : BaseController() {

	@Operation(summary = "Get my plan", description = "With how many students I have, and which of my groups are open. While `limitsOn` is false nothing is refused. " +
		"In the 7 days after a plan (`ended`) only adding students is refused.")
	@GetMapping("/plan")
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt): BaseResponse<TeacherPlanResponse> = ok(plans.of(jwt.userId))

	@Operation(summary = "List the plans I can choose", description = "From the smallest to the biggest, with what is left to pay for each, and which product to buy in the store. Show the price of the store itself: for a bigger plan in the middle of a month, only the store knows it.")
	@GetMapping("/plans")
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun choices(@AuthenticationPrincipal jwt: Jwt): BaseResponse<List<PlanChoiceResponse>> = ok(plans.choices(jwt.userId))

	@Operation(summary = "See where I can buy a plan")
	@GetMapping("/plan/stores")
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun buying(@AuthenticationPrincipal jwt: Jwt): BaseResponse<BuyingResponse> = ok(purchases.buying(jwt.userId))

	@Operation(
		summary = "Say that I bought a plan in a store",
		description = "The backend asks the store, and only then starts the plan. It can be sent again at any time, to look again or to restore a purchase. " +
			"On Google Play the backend also acknowledges or consumes the purchase, so the app must not do that. In the App Store the app finishes the transaction after this answer.",
	)
	@PostMapping("/plan/purchases")
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun confirm(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: ConfirmPurchaseRequest): BaseResponse<ConfirmedPurchaseResponse> =
		ok(purchases.confirm(jwt.userId, request))

	@Operation(summary = "List what I paid for my plans", description = "The latest first. `page` starts at 0 and `size` is at most 100.")
	@GetMapping("/plan/payments")
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun payments(@AuthenticationPrincipal jwt: Jwt, @RequestParam(defaultValue = "0") page: Int, @RequestParam(defaultValue = "20") size: Int): BaseResponse<PageResponse<PlanPaymentResponse>> =
		ok(purchases.receipts(jwt.userId, page, size))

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
