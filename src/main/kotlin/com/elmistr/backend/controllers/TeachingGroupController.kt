package com.elmistr.backend.controllers

import com.elmistr.backend.enums.SeasonStatus
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.requests.GroupStudentsRequest
import com.elmistr.backend.requests.NewStudentRequest
import com.elmistr.backend.requests.UpdateGroupRequest
import com.elmistr.backend.requests.UpdateGroupStudentRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.GroupDetailsResponse
import com.elmistr.backend.responses.GroupOverviewResponse
import com.elmistr.backend.responses.GroupResponse
import com.elmistr.backend.responses.GroupStudentResponse
import com.elmistr.backend.responses.NewStudentResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SeasonOverviewResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.GroupListFilter
import com.elmistr.backend.services.GroupStudentService
import com.elmistr.backend.services.OverviewService
import com.elmistr.backend.services.TeachingGroupService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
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
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.Locale
import java.util.UUID

@Tag(name = "Teaching groups", description = "The groups of a teacher. Those in the season of a center can only be read. Add one with `POST /api/me/teacher/seasons/{id}/groups`.")
@RestController
@RequestMapping("/api/me/teacher/groups")
class TeachingGroupController(private val groups: TeachingGroupService, private val students: GroupStudentService, private val overview: OverviewService) : BaseController() {

	@Operation(
		summary = "List my groups",
		description = "Of all seasons, also those where a center gave me the group. `search` matches part of the name, and `status` is that of the season. " + PAGING + " Sort by `name`. Those of the latest season first by default.",
	)
	@GetMapping
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun list(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) seasonId: UUID?,
		@RequestParam(required = false) grade: String?,
		@RequestParam(required = false) status: SeasonStatus?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@RequestParam(required = false) sort: String?,
	): BaseResponse<PageResponse<GroupOverviewResponse>> = ok(overview.groups(GroupListFilter(search, seasonId, grade, status), page, size, sort, teacherId = jwt.userId))

	@Operation(
		summary = "List the seasons of my groups",
		description = "To filter the groups and sessions by `seasonId`. The latest first. `search` matches part of the name of the center that owns the season, and `id` finds one. `page` starts at 0 and `size` is at most 100.",
	)
	@GetMapping("/seasons")
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun seasons(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) id: UUID?,
		@RequestParam(required = false) search: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<SeasonOverviewResponse>> = ok(overview.seasons(id, search, page, size, teacherId = jwt.userId))

	@Operation(summary = "Get a group with its students")
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_SEASONS_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<GroupDetailsResponse> = ok(groups.get(jwt.userId, id, byTeacher = true))

	@Operation(summary = "Update a group", description = "Fields left out are not changed. When `slotIds` is sent, it replaces all of them, and slots left out are free again.")
	@PatchMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun update(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: UpdateGroupRequest): BaseResponse<GroupResponse> =
		ok(groups.update(jwt.userId, id, request))

	@Operation(summary = "Delete a group without students", description = "Its slots are free again. Refused when it already had a session.")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun delete(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<Void> = done { groups.delete(jwt.userId, id) }

	@Operation(
		summary = "Save who is in a group",
		description = "Send everyone: a student left out leaves the group. Choose from `GET /api/me/teacher/seasons/{id}/students`. " +
			"A student is in one group of a season, so someone from another group moves here and keeps how they pay.",
	)
	@PutMapping("/{id}/students")
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun replaceStudents(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: GroupStudentsRequest): BaseResponse<GroupDetailsResponse> =
		ok(students.replace(jwt.userId, id, request))

	@Operation(
		summary = "Create a new student in a group",
		description = "For a student who joined the teacher outside the app. The parent is invited on WhatsApp, and sees the student after signing up with " +
			"this number. If the number already has a student with this name, that student is added. Different spellings of Arabic letters, such as أ and ا, are the same name. " +
			"`STUDENT_IN_GROUP` names the group of this season that they are already in. To move them, use `PUT /{id}/students`. Only for approved teachers.",
	)
	@PostMapping("/{id}/students")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun addStudent(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: NewStudentRequest, @Parameter(hidden = true) locale: Locale,
	): BaseResponse<NewStudentResponse> = ok(students.add(jwt.userId, id, request, locale.language))

	@Operation(summary = "Change how a student pays", description = "Fields left out are not changed.")
	@PatchMapping("/{id}/students/{kind}/{studentId}")
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun updateStudent(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable kind: StudentKind, @PathVariable studentId: UUID,
		@Valid @RequestBody request: UpdateGroupStudentRequest,
	): BaseResponse<GroupStudentResponse> = ok(students.update(jwt.userId, id, kind, studentId, request))

	@Operation(summary = "Remove a student from a group", description = "They stay a student of the teacher.")
	@DeleteMapping("/{id}/students/{kind}/{studentId}")
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun removeStudent(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable kind: StudentKind, @PathVariable studentId: UUID): BaseResponse<Void> =
		done { students.remove(jwt.userId, id, kind, studentId) }
}
