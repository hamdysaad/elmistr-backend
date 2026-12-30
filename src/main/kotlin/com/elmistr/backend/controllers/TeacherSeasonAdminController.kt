package com.elmistr.backend.controllers

import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.requests.CreateGroupRequest
import com.elmistr.backend.requests.CreateSeasonRequest
import com.elmistr.backend.requests.CreateSlotsRequest
import com.elmistr.backend.requests.GroupStudentsRequest
import com.elmistr.backend.requests.SlotRequest
import com.elmistr.backend.requests.UpdateGroupRequest
import com.elmistr.backend.requests.UpdateGroupStudentRequest
import com.elmistr.backend.requests.UpdateSeasonRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.GroupDetailsResponse
import com.elmistr.backend.responses.GroupResponse
import com.elmistr.backend.responses.GroupStudentResponse
import com.elmistr.backend.responses.SeasonResponse
import com.elmistr.backend.responses.SeasonSlotResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.GroupStudentService
import com.elmistr.backend.services.SeasonService
import com.elmistr.backend.services.SlotService
import com.elmistr.backend.services.TeachingGroupService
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
	name = "Manage teacher seasons",
	description = "For admins: a teacher's own seasons, with the same rules as for the teacher at `/api/me/teacher`. Reading them is under Users. " +
		"The season of a center is changed at `/api/centers/{centerId}/seasons`.",
)
@RestController
@RequestMapping("/api/users/{userId}")
class TeacherSeasonAdminController(
	private val users: UserService,
	private val seasons: SeasonService,
	private val slots: SlotService,
	private val groups: TeachingGroupService,
	private val students: GroupStudentService,
) : BaseController() {

	@Operation(summary = "Create a season for a teacher", description = "Its dates cannot overlap another season of the teacher.")
	@PostMapping("/seasons")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun create(@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @Valid @RequestBody request: CreateSeasonRequest): BaseResponse<SeasonResponse> =
		ok(seasons.create(users.requireTeacher(jwt.userId, userId), request))

	@Operation(summary = "Change the dates of a teacher's season", description = "Fields left out are not changed.")
	@PatchMapping("/seasons/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun update(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: UpdateSeasonRequest,
	): BaseResponse<SeasonResponse> = ok(seasons.update(users.requireTeacher(jwt.userId, userId), id, request))

	@Operation(summary = "Delete a teacher's season without groups")
	@DeleteMapping("/seasons/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun delete(@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @PathVariable id: UUID): BaseResponse<Void> =
		done { seasons.delete(users.requireTeacher(jwt.userId, userId), id) }

	@Operation(summary = "List the slots of a teacher's season", description = "From Saturday, each with the group that meets then. It is null while the slot is free.")
	@GetMapping("/seasons/{id}/slots")
	@PreAuthorize("hasAuthority('USER_READ')")
	fun slots(@PathVariable userId: UUID, @PathVariable id: UUID): BaseResponse<List<SeasonSlotResponse>> = ok(slots.list(userId, id))

	@Operation(summary = "Add slots to a teacher's season", description = "All or none. None can overlap another slot or group of the teacher.")
	@PostMapping("/seasons/{id}/slots")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun addSlots(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: CreateSlotsRequest,
	): BaseResponse<List<SeasonSlotResponse>> = ok(slots.add(users.requireTeacher(jwt.userId, userId), id, request))

	@Operation(summary = "Change the time of a teacher's slot", description = "Also moves the group that meets then. Sessions that were held keep their time.")
	@PutMapping("/slots/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun updateSlot(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: SlotRequest,
	): BaseResponse<SeasonSlotResponse> = ok(slots.update(users.requireTeacher(jwt.userId, userId), id, request))

	@Operation(summary = "Delete a free slot of a teacher", description = "One that a group uses must be taken out of the group first.")
	@DeleteMapping("/slots/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun deleteSlot(@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @PathVariable id: UUID): BaseResponse<Void> =
		done { slots.delete(users.requireTeacher(jwt.userId, userId), id) }

	@Operation(summary = "Add a group to a teacher's season", description = "With one or more free slots of the season. The teacher must teach in this grade and at this place.")
	@PostMapping("/seasons/{id}/groups")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun addGroup(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: CreateGroupRequest,
	): BaseResponse<GroupResponse> = ok(groups.create(users.requireTeacher(jwt.userId, userId), id, request))

	@Operation(summary = "Update a teacher's group", description = "Fields left out are not changed. When `slotIds` is sent, it replaces all of them, and those left out are free again.")
	@PatchMapping("/groups/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun updateGroup(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: UpdateGroupRequest,
	): BaseResponse<GroupResponse> = ok(groups.update(users.requireTeacher(jwt.userId, userId), id, request))

	@Operation(summary = "Delete a teacher's group", description = "Only without students, and when it never had a session.")
	@DeleteMapping("/groups/{id}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE')")
	fun deleteGroup(@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @PathVariable id: UUID): BaseResponse<Void> =
		done { groups.delete(users.requireTeacher(jwt.userId, userId), id) }

	@Operation(
		summary = "Save who is in a teacher's group",
		description = "Send everyone: a student left out leaves the group. Only students of the teacher can be added. " +
			"Someone from another group of the season moves here and keeps how they pay.",
	)
	@PutMapping("/groups/{id}/students")
	@PreAuthorize("hasAuthority('SEASON_UPDATE') and hasAuthority('MEMBERSHIP_UPDATE')")
	fun replaceStudents(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @PathVariable id: UUID, @Valid @RequestBody request: GroupStudentsRequest,
	): BaseResponse<GroupDetailsResponse> = ok(students.replace(users.requireTeacher(jwt.userId, userId), id, request))

	@Operation(summary = "Change how a student pays for a teacher's group", description = "Fields left out are not changed.")
	@PatchMapping("/groups/{id}/students/{kind}/{studentId}")
	@PreAuthorize("hasAuthority('SEASON_UPDATE') and hasAuthority('MEMBERSHIP_UPDATE')")
	fun updateStudent(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable userId: UUID, @PathVariable id: UUID, @PathVariable kind: StudentKind, @PathVariable studentId: UUID,
		@Valid @RequestBody request: UpdateGroupStudentRequest,
	): BaseResponse<GroupStudentResponse> = ok(students.update(users.requireTeacher(jwt.userId, userId), id, kind, studentId, request))
}
