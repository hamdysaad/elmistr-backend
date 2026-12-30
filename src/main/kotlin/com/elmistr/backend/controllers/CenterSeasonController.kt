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

@Tag(
	name = "Center seasons",
	description = "A center's own seasons, with groups that its teachers teach there. The teachers start the sessions, but cannot change the groups. " +
		"Those that teachers made themselves are at `GET /api/me/center/teachers/{id}/seasons`.",
)
@RestController
@RequestMapping("/api/me/center")
class CenterSeasonController(private val seasons: CenterSeasonService) : BaseController() {

	@Operation(summary = "List the seasons of my center", description = "The latest first.")
	@GetMapping("/seasons")
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun list(@AuthenticationPrincipal jwt: Jwt): BaseResponse<List<SeasonResponse>> = ok(seasons.list(jwt.center))

	@Operation(summary = "Get a season of my center with its groups")
	@GetMapping("/seasons/{id}")
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<SeasonDetailsResponse> = ok(seasons.get(jwt.center, id))

	@Operation(summary = "Create a season for my center", description = "Its dates cannot overlap another season of the center.")
	@PostMapping("/seasons")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun create(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: CreateSeasonRequest): BaseResponse<SeasonResponse> = ok(seasons.create(jwt.center, request))

	@Operation(summary = "Change the dates of a season of my center", description = "Fields left out are not changed.")
	@PatchMapping("/seasons/{id}")
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun update(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: UpdateSeasonRequest): BaseResponse<SeasonResponse> =
		ok(seasons.update(jwt.center, id, request))

	@Operation(summary = "Delete a season of my center without groups")
	@DeleteMapping("/seasons/{id}")
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun delete(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<Void> = done { seasons.delete(jwt.center, id) }

	@Operation(summary = "List the slots of a season of my center", description = "From Saturday, each with the group that meets then. It is null while the slot is free.")
	@GetMapping("/seasons/{id}/slots")
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun slots(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<List<SeasonSlotResponse>> = ok(seasons.slots(jwt.center, id))

	@Operation(summary = "Add slots to a season of my center", description = "All or none. They can be at the same time, for groups of different teachers.")
	@PostMapping("/seasons/{id}/slots")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun addSlots(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: CreateSlotsRequest): BaseResponse<List<SeasonSlotResponse>> =
		ok(seasons.addSlots(jwt.center, id, request))

	@Operation(summary = "Change the time of a slot of my center", description = "Also moves the group that meets then. Sessions that were held keep their time.")
	@PutMapping("/slots/{id}")
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun updateSlot(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: SlotRequest): BaseResponse<SeasonSlotResponse> =
		ok(seasons.updateSlot(jwt.center, id, request))

	@Operation(summary = "Delete a free slot of my center", description = "One that a group uses must be taken out of the group first.")
	@DeleteMapping("/slots/{id}")
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun deleteSlot(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<Void> = done { seasons.deleteSlot(jwt.center, id) }

	@Operation(
		summary = "Add a group to a season of my center",
		description = "The teacher must teach at the center and in this grade, and be free at the times of the chosen slots. `SLOT_TAKEN` names a group that meets at the center, " +
			"and `TEACHER_BUSY` means that the teacher has one somewhere else.",
	)
	@PostMapping("/seasons/{id}/groups")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun addGroup(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: CreateCenterGroupRequest): BaseResponse<GroupResponse> =
		ok(seasons.createGroup(jwt.center, id, request))

	@Operation(summary = "Get a group of my center with its students", description = "Any that meets there, also in a teacher's own season.")
	@GetMapping("/groups/{id}")
	@PreAuthorize("hasAuthority('MY_CENTER_READ') and hasAuthority('MY_STUDENTS_READ')")
	fun group(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<GroupDetailsResponse> = ok(seasons.group(jwt.center, id))

	@Operation(summary = "Update a group in a season of my center", description = "Fields left out are not changed. When `slotIds` is sent, it replaces all of them, and those left out are free again.")
	@PatchMapping("/groups/{id}")
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun updateGroup(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: UpdateCenterGroupRequest): BaseResponse<GroupResponse> =
		ok(seasons.updateGroup(jwt.center, id, request))

	@Operation(summary = "Delete a group in a season of my center", description = "Only without students, and when it never had a session.")
	@DeleteMapping("/groups/{id}")
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun deleteGroup(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<Void> = done { seasons.deleteGroup(jwt.center, id) }

	@Operation(
		summary = "Save who is in a group of my center",
		description = "Send everyone: a student left out leaves the group. Only students of the center (`GET /api/me/students`) can be added, and they also become " +
			"students of the teacher. Someone from another group of this teacher in the season moves here and keeps how they pay.",
	)
	@PutMapping("/groups/{id}/students")
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE') and hasAuthority('MY_STUDENTS_UPDATE')")
	fun replaceStudents(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: GroupStudentsRequest): BaseResponse<GroupDetailsResponse> =
		ok(seasons.replaceStudents(jwt.userId, jwt.center, id, request))

	@Operation(summary = "Change how a student pays for a group of my center", description = "Fields left out are not changed.")
	@PatchMapping("/groups/{id}/students/{kind}/{studentId}")
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE') and hasAuthority('MY_STUDENTS_UPDATE')")
	fun updateStudent(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable kind: StudentKind, @PathVariable studentId: UUID,
		@Valid @RequestBody request: UpdateGroupStudentRequest,
	): BaseResponse<GroupStudentResponse> = ok(seasons.updateStudent(jwt.center, id, kind, studentId, request))

	/** The center that this person signs in for. */
	private val Jwt.center: UUID get() = seasons.centerOf(userId)
}
