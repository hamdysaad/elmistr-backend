package com.elmistr.backend.controllers

import com.elmistr.backend.requests.CreateGroupRequest
import com.elmistr.backend.requests.CreateSeasonRequest
import com.elmistr.backend.requests.CreateSlotsRequest
import com.elmistr.backend.requests.UpdateSeasonRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.GroupResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SeasonDetailsResponse
import com.elmistr.backend.responses.SeasonResponse
import com.elmistr.backend.responses.SeasonSlotResponse
import com.elmistr.backend.responses.SeasonStudentResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.TeachingGroupService
import com.elmistr.backend.services.SeasonService
import com.elmistr.backend.services.SlotService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Tag(
	name = "Teaching seasons",
	description = "The seasons of a teacher, such as a school year. Those with a `center` belong to it: they show only the groups this teacher has there, " +
		"and only the center can change them. A season is `SAVED` after its last day, and can then only be read. " +
		"Works while the account is under review.",
)
@RestController
@RequestMapping("/api/me/teacher/seasons")
class SeasonController(private val seasons: SeasonService, private val groups: TeachingGroupService, private val slots: SlotService) : BaseController() {

	@Operation(summary = "List my seasons", description = "The latest first, also those of centers where I teach a group.")
	@GetMapping
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun list(@AuthenticationPrincipal jwt: Jwt): BaseResponse<List<SeasonResponse>> = ok(seasons.list(jwt.userId))

	@Operation(summary = "Get a season with its groups")
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<SeasonDetailsResponse> = ok(seasons.get(jwt.userId, id, byTeacher = true))

	@Operation(summary = "Create a season", description = "Its dates cannot overlap another season of my own.")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun create(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: CreateSeasonRequest): BaseResponse<SeasonResponse> =
		ok(seasons.create(jwt.userId, request))

	@Operation(summary = "Change the dates of a season", description = "Fields left out are not changed.")
	@PatchMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun update(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: UpdateSeasonRequest): BaseResponse<SeasonResponse> =
		ok(seasons.update(jwt.userId, id, request))

	@Operation(summary = "Delete a season without groups")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun delete(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<Void> = done { seasons.delete(jwt.userId, id) }

	@Operation(
		summary = "List my students with their group in a season",
		description = "To choose who goes in a group, send its `grade`: students who have not said what they study are included. " +
			"`inGroup` is true for only those in a group, and false for only those in none. `search` matches part of the name. In order of name.",
	)
	@GetMapping("/{id}/students")
	@PreAuthorize("hasAuthority('MY_SEASONS_READ') and hasAuthority('MY_STUDENTS_READ')")
	fun students(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) grade: String?,
		@RequestParam(required = false) inGroup: Boolean?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<SeasonStudentResponse>> = ok(seasons.students(jwt.userId, id, search, grade, inGroup, page, size))

	@Operation(summary = "List the slots of a season", description = "From Saturday. `group` is null while a slot is free. Only for a season of my own.")
	@GetMapping("/{id}/slots")
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun slots(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<List<SeasonSlotResponse>> = ok(slots.list(jwt.userId, id, byTeacher = true))

	@Operation(
		summary = "Add slots to a season",
		description = "The times when I can teach. They are free until a group takes them. All are added, or none. `SLOT_EXISTS` is for a time that meets " +
			"another free slot or two in the request, and `SLOT_TAKEN` names the group that already meets then.",
	)
	@PostMapping("/{id}/slots")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun addSlots(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: CreateSlotsRequest): BaseResponse<List<SeasonSlotResponse>> =
		ok(slots.add(jwt.userId, id, request))

	@Operation(
		summary = "Add a group to a season",
		description = "Its grade and place must be in the teacher's profile. It takes one or more free slots of the season, which must be added first. " +
			"`SLOT_TAKEN` names the group that already meets then.",
	)
	@PostMapping("/{id}/groups")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun addGroup(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: CreateGroupRequest): BaseResponse<GroupResponse> =
		ok(groups.create(jwt.userId, id, request))
}
