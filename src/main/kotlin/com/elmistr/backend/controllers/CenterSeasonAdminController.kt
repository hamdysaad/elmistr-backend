package com.elmistr.backend.controllers

import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.requests.CreateCenterGroupRequest
import com.elmistr.backend.requests.CreateSeasonRequest
import com.elmistr.backend.requests.CreateSlotsRequest
import com.elmistr.backend.requests.SlotRequest
import com.elmistr.backend.requests.GroupStudentsRequest
import com.elmistr.backend.requests.UpdateCenterGroupRequest
import com.elmistr.backend.requests.UpdateGroupStudentRequest
import com.elmistr.backend.requests.UpdateSeasonRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.GroupDetailsResponse
import com.elmistr.backend.responses.GroupResponse
import com.elmistr.backend.responses.GroupStudentResponse
import com.elmistr.backend.responses.SeasonDetailsResponse
import com.elmistr.backend.responses.SeasonResponse
import com.elmistr.backend.responses.SeasonSlotResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.CenterSeasonService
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
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Tag(name = "Manage center seasons", description = "For admins: the seasons of any center, with the same rules as for the center itself at `/api/me/center`.")
@RestController
@RequestMapping("/api/centers/{centerId}")
class CenterSeasonAdminController(private val seasons: CenterSeasonService) : BaseController() {

	@Operation(summary = "List the seasons of a center", description = "The latest first.")
	@GetMapping("/seasons")
	@PreAuthorize("hasAuthority('CENTER_READ')")
	fun list(@PathVariable centerId: UUID): BaseResponse<List<SeasonResponse>> = ok(seasons.list(centerId))

	@Operation(summary = "Get a season of a center with its groups")
	@GetMapping("/seasons/{id}")
	@PreAuthorize("hasAuthority('CENTER_READ')")
	fun get(@PathVariable centerId: UUID, @PathVariable id: UUID): BaseResponse<SeasonDetailsResponse> = ok(seasons.get(centerId, id))

	@Operation(summary = "Create a season for a center", description = "Its dates cannot overlap another season of the center.")
	@PostMapping("/seasons")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun create(@PathVariable centerId: UUID, @Valid @RequestBody request: CreateSeasonRequest): BaseResponse<SeasonResponse> = ok(seasons.create(centerId, request))

	@Operation(summary = "Change the dates of a season of a center", description = "Fields left out are not changed.")
	@PatchMapping("/seasons/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun update(@PathVariable centerId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: UpdateSeasonRequest): BaseResponse<SeasonResponse> =
		ok(seasons.update(centerId, id, request))

	@Operation(summary = "Delete a season of a center without groups")
	@DeleteMapping("/seasons/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun delete(@PathVariable centerId: UUID, @PathVariable id: UUID): BaseResponse<Void> = done { seasons.delete(centerId, id) }

	@Operation(summary = "List the slots of a season of a center", description = "From Saturday, each with the group that meets then. It is null while the slot is free.")
	@GetMapping("/seasons/{id}/slots")
	@PreAuthorize("hasAuthority('CENTER_READ')")
	fun slots(@PathVariable centerId: UUID, @PathVariable id: UUID): BaseResponse<List<SeasonSlotResponse>> = ok(seasons.slots(centerId, id))

	@Operation(summary = "Add slots to a season of a center", description = "All or none. They can be at the same time, for groups of different teachers.")
	@PostMapping("/seasons/{id}/slots")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun addSlots(@PathVariable centerId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: CreateSlotsRequest): BaseResponse<List<SeasonSlotResponse>> =
		ok(seasons.addSlots(centerId, id, request))

	@Operation(summary = "Change the time of a slot of a center", description = "Also moves the group that meets then. Sessions that were held keep their time.")
	@PutMapping("/slots/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun updateSlot(@PathVariable centerId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: SlotRequest): BaseResponse<SeasonSlotResponse> =
		ok(seasons.updateSlot(centerId, id, request))

	@Operation(summary = "Delete a free slot of a center", description = "One that a group uses must be taken out of the group first.")
	@DeleteMapping("/slots/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun deleteSlot(@PathVariable centerId: UUID, @PathVariable id: UUID): BaseResponse<Void> = done { seasons.deleteSlot(centerId, id) }

	@Operation(
		summary = "Add a group to a season of a center",
		description = "The teacher must teach at the center and in this grade, and be free at the times of the chosen slots. `SLOT_TAKEN` names a group that meets at the center, " +
			"and `TEACHER_BUSY` means that the teacher has one somewhere else.",
	)
	@PostMapping("/seasons/{id}/groups")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun addGroup(@PathVariable centerId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: CreateCenterGroupRequest): BaseResponse<GroupResponse> =
		ok(seasons.createGroup(centerId, id, request))

	@Operation(summary = "Get a group of a center with its students", description = "Any that meets there, also in a teacher's own season.")
	@GetMapping("/groups/{id}")
	@PreAuthorize("hasAuthority('CENTER_READ') and hasAuthority('MEMBERSHIP_READ')")
	fun group(@PathVariable centerId: UUID, @PathVariable id: UUID): BaseResponse<GroupDetailsResponse> = ok(seasons.group(centerId, id))

	@Operation(summary = "Update a group in a season of a center", description = "Fields left out are not changed. When `slotIds` is sent, it replaces all of them, and those left out are free again.")
	@PatchMapping("/groups/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun updateGroup(@PathVariable centerId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: UpdateCenterGroupRequest): BaseResponse<GroupResponse> =
		ok(seasons.updateGroup(centerId, id, request))

	@Operation(summary = "Delete a group in a season of a center", description = "Only without students, and when it never had a session.")
	@DeleteMapping("/groups/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun deleteGroup(@PathVariable centerId: UUID, @PathVariable id: UUID): BaseResponse<Void> = done { seasons.deleteGroup(centerId, id) }

	@Operation(
		summary = "Save who is in a group of a center",
		description = "Send everyone: a student left out leaves the group. Only students of the center (`GET /api/centers/{centerId}/students`) can be added, and they also become " +
			"students of the teacher. Someone from another group of this teacher in the season moves here and keeps how they pay.",
	)
	@PutMapping("/groups/{id}/students")
	@PreAuthorize("hasAuthority('SEASON_UPDATE') and hasAuthority('MEMBERSHIP_UPDATE')")
	fun replaceStudents(@AuthenticationPrincipal jwt: Jwt, @PathVariable centerId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: GroupStudentsRequest): BaseResponse<GroupDetailsResponse> =
		ok(seasons.replaceStudents(jwt.userId, centerId, id, request))

	@Operation(summary = "Change how a student pays for a group of a center", description = "Fields left out are not changed.")
	@PatchMapping("/groups/{id}/students/{kind}/{studentId}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE') and hasAuthority('MEMBERSHIP_UPDATE')")
	fun updateStudent(
		@PathVariable centerId: UUID, @PathVariable id: UUID, @PathVariable kind: StudentKind, @PathVariable studentId: UUID,
		@Valid @RequestBody request: UpdateGroupStudentRequest,
	): BaseResponse<GroupStudentResponse> = ok(seasons.updateStudent(centerId, id, kind, studentId, request))
}
