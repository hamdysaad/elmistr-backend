package com.elmistr.backend.controllers

import com.elmistr.backend.enums.SeasonStatus
import com.elmistr.backend.enums.SessionStatus
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.GroupOverviewResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SessionDetailsResponse
import com.elmistr.backend.responses.SeasonOverviewResponse
import com.elmistr.backend.responses.SessionOverviewResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.CenterSeasonService
import com.elmistr.backend.services.GroupListFilter
import com.elmistr.backend.services.OverviewService
import com.elmistr.backend.services.SessionListFilter
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import java.time.LocalDate
import java.util.UUID
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Center groups and sessions", description = "For center accounts: those of all teachers that meet at the center.")
@RestController
@RequestMapping("/api/me/center")
class CenterOverviewController(private val overview: OverviewService, private val centers: CenterSeasonService) : BaseController() {

	@Operation(
		summary = "List the groups at my center",
		description = "`search` matches part of the name of the group or its teacher. `status` is that of the season. " + PAGING + " Sort by `name`. Those of the latest season first by default.",
	)
	@GetMapping("/groups")
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun groups(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) seasonId: UUID?,
		@RequestParam(required = false) grade: String?,
		@RequestParam(required = false) status: SeasonStatus?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@RequestParam(required = false) sort: String?,
	): BaseResponse<PageResponse<GroupOverviewResponse>> = ok(overview.groups(GroupListFilter(search, seasonId, grade, status), page, size, sort, centers.centerOf(jwt.userId)))

	@Operation(
		summary = "List the seasons of the groups at my center",
		description = "To filter the groups and sessions by `seasonId`. Only seasons with a group that meets here, the latest first. `search` matches part of the name of the center that owns the season or of a teacher in it, and `id` finds one. `page` starts at 0 and `size` is at most 100.",
	)
	@GetMapping("/groups/seasons")
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun seasons(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) id: UUID?,
		@RequestParam(required = false) search: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<SeasonOverviewResponse>> = ok(overview.seasons(id, search, page, size, centers.centerOf(jwt.userId)))

	@Operation(
		summary = "List the sessions at my center",
		description = "The lessons that were started, the latest first. `search` matches part of the name of the group or its teacher. `from` and `to` are the first and last day. `page` starts at 0 and `size` is at most 100.",
	)
	@GetMapping("/sessions")
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun sessions(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) seasonId: UUID?,
		@RequestParam(required = false) grade: String?,
		@RequestParam(required = false) status: SessionStatus?,
		@RequestParam(required = false) from: LocalDate?,
		@RequestParam(required = false) to: LocalDate?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<SessionOverviewResponse>> = ok(overview.sessions(SessionListFilter(search, seasonId, grade, status, from, to), page, size, centers.centerOf(jwt.userId)))

	@Operation(summary = "Get a session at my center with the attendance of its students")
	@GetMapping("/sessions/{id}")
	@PreAuthorize("hasAuthority('MY_CENTER_READ') and hasAuthority('MY_STUDENTS_READ')")
	fun session(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<SessionDetailsResponse> =
		ok(overview.sessionAt(centers.centerOf(jwt.userId), id))
}
