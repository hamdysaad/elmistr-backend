package com.elmistr.backend.controllers

import com.elmistr.backend.enums.SessionStatus
import com.elmistr.backend.responses.BaseResponse
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.multipart.MultipartFile
import org.springframework.http.MediaType
import org.springframework.http.HttpStatus
import jakarta.validation.Valid
import com.elmistr.backend.services.CenterMediaService
import com.elmistr.backend.responses.CenterMediaResponse
import com.elmistr.backend.requests.UpdateCenterRequest
import com.elmistr.backend.requests.AddOwnStudentRequest
import org.springframework.web.bind.annotation.PathVariable
import com.elmistr.backend.services.CenterPeopleService
import com.elmistr.backend.responses.StudentResponse
import com.elmistr.backend.responses.StudyGroupResponse
import com.elmistr.backend.responses.CenterTeacherResponse
import com.elmistr.backend.responses.GroupDetailsResponse
import com.elmistr.backend.responses.CenterStudentResponse
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.responses.AttendanceResponse
import com.elmistr.backend.responses.CenterResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SeasonDetailsResponse
import com.elmistr.backend.responses.SeasonResponse
import com.elmistr.backend.responses.SessionDetailsResponse
import com.elmistr.backend.responses.SessionResponse
import com.elmistr.backend.responses.TeacherOption
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.CenterService
import com.elmistr.backend.services.SessionFilter
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.util.UUID

@Tag(name = "My center", description = "For center accounts. Its students are at `GET /api/me/students`.")
@RestController
@RequestMapping("/api/me/center")
class MyCenterController(private val centers: CenterService, private val people: CenterPeopleService, private val media: CenterMediaService) : BaseController() {
	@Operation(summary = "Get my center")
	@GetMapping
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt): BaseResponse<CenterResponse> = ok(centers.own(jwt.userId))

	@Operation(summary = "List the teachers of my center", description = "Without phone numbers or emails. `search` matches part of the name. Sort by `name`.")
	@GetMapping("/teachers")
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun teachers(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) search: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@RequestParam(required = false) sort: String?,
	): BaseResponse<PageResponse<TeacherOption>> = ok(centers.ownTeachers(jwt.userId, search, page, size, sort))

	@Operation(summary = "Get a teacher of my center", description = "Their profile and what they charge at centers, without contact details or documents.")
	@GetMapping("/teachers/{id}")
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun teacher(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<CenterTeacherResponse> = ok(people.teacher(jwt.userId, id))

	@Operation(summary = "List the students a teacher has at my center", description = "In order of name, with everyone in the teacher's groups that meet there.")
	@GetMapping("/teachers/{id}/students")
	@PreAuthorize("hasAuthority('MY_CENTER_READ') and hasAuthority('MY_STUDENTS_READ')")
	fun teacherStudents(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<StudentResponse>> = ok(people.studentsOfTeacher(jwt.userId, id, page, size))

	@Operation(summary = "List the seasons a teacher has at my center", description = "The latest first. Counts only the groups that meet at my center.")
	@GetMapping("/teachers/{id}/seasons")
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun teacherSeasons(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<List<SeasonResponse>> = ok(people.seasonsOfTeacher(jwt.userId, id))

	@Operation(summary = "Get a teacher's season with its groups at my center")
	@GetMapping("/teachers/{id}/seasons/{seasonId}")
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun teacherSeason(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable seasonId: UUID): BaseResponse<SeasonDetailsResponse> =
		ok(people.seasonOfTeacher(jwt.userId, id, seasonId))

	@Operation(
		summary = "Get a teacher's group at my center with its students",
		description = "Everyone in the group, also those who are not students of my center. Their details are at `/students/{kind}/{id}`.",
	)
	@GetMapping("/teachers/{id}/groups/{groupId}")
	@PreAuthorize("hasAuthority('MY_CENTER_READ') and hasAuthority('MY_STUDENTS_READ')")
	fun teacherGroup(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable groupId: UUID): BaseResponse<GroupDetailsResponse> =
		ok(people.groupOfTeacher(jwt.userId, id, groupId))

	@Operation(summary = "List a teacher's sessions at my center", description = "The lessons that were started, the latest first. `search` matches part of the name of the group. `from` and `to` are the first and last day.")
	@GetMapping("/teachers/{id}/sessions")
	@PreAuthorize("hasAuthority('MY_CENTER_READ')")
	fun teacherSessions(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@RequestParam(required = false) seasonId: UUID?,
		@RequestParam(required = false) groupId: UUID?,
		@RequestParam(required = false) status: SessionStatus?,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) grade: String?,
		@RequestParam(required = false) from: LocalDate?,
		@RequestParam(required = false) to: LocalDate?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<SessionResponse>> = ok(people.sessionsOfTeacher(jwt.userId, id, SessionFilter(seasonId, groupId, status, search, grade, from, to), page, size))

	@Operation(summary = "Get a teacher's session at my center with the attendance of its students")
	@GetMapping("/teachers/{id}/sessions/{sessionId}")
	@PreAuthorize("hasAuthority('MY_CENTER_READ') and hasAuthority('MY_STUDENTS_READ')")
	fun teacherSession(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable sessionId: UUID): BaseResponse<SessionDetailsResponse> =
		ok(people.sessionOfTeacher(jwt.userId, id, sessionId))

	@Operation(summary = "Get the attendance of a student at my center", description = "Only sessions of groups that meet here, the latest first, with the totals.")
	@GetMapping("/students/{kind}/{id}/attendance")
	@PreAuthorize("hasAuthority('MY_CENTER_READ') and hasAuthority('MY_STUDENTS_READ')")
	fun studentAttendance(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable kind: StudentKind,
		@PathVariable id: UUID,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<AttendanceResponse> = ok(people.attendanceOfStudent(jwt.userId, kind, id, page, size))

	@Operation(summary = "Get a student of my center", description = "Also someone who only comes for a group that meets here, with `ownStudent` false. Without contact details.")
	@GetMapping("/students/{kind}/{id}")
	@PreAuthorize("hasAuthority('MY_CENTER_READ') and hasAuthority('MY_STUDENTS_READ')")
	fun student(@AuthenticationPrincipal jwt: Jwt, @PathVariable kind: StudentKind, @PathVariable id: UUID): BaseResponse<CenterStudentResponse> =
		ok(people.student(jwt.userId, kind, id))

	@Operation(summary = "List the groups a student is in at my center", description = "With the teacher and season of each. The latest first, also in seasons that have ended.")
	@GetMapping("/students/{kind}/{id}/study-groups")
	@PreAuthorize("hasAuthority('MY_CENTER_READ') and hasAuthority('MY_STUDENTS_READ')")
	fun studentGroups(@AuthenticationPrincipal jwt: Jwt, @PathVariable kind: StudentKind, @PathVariable id: UUID): BaseResponse<List<StudyGroupResponse>> =
		ok(people.groupsOfStudent(jwt.userId, kind, id))

	@Operation(summary = "Update my center", description = "Fields left out are not changed. Only admins activate, deactivate or delete a center, or change its teachers.")
	@PatchMapping
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun update(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: UpdateCenterRequest): BaseResponse<CenterResponse> =
		ok(centers.updateOwn(jwt.userId, request))

	@Operation(
		summary = "Add an image or video of my center",
		description = "A JPEG or PNG up to 10 MB, or an MP4 up to 50 MB. A center can have 20 images and 5 videos.",
	)
	@PostMapping("/media", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun addMedia(@AuthenticationPrincipal jwt: Jwt, @RequestPart file: MultipartFile): BaseResponse<CenterMediaResponse> =
		ok(media.upload(centers.ownId(jwt.userId), file, file.size))

	@Operation(summary = "Delete an image or video of my center")
	@DeleteMapping("/media/{mediaId}")
	@PreAuthorize("hasAuthority('MY_CENTER_UPDATE')")
	fun removeMedia(@AuthenticationPrincipal jwt: Jwt, @PathVariable mediaId: UUID): BaseResponse<Void> = done { media.remove(centers.ownId(jwt.userId), mediaId) }

	@Operation(
		summary = "Add a student to my center",
		description = "The student must be registered. `identifier` is the email or phone number of the user, and `name` the first or full name " +
			"of the user or of the child who will learn here. Both must match. Adding one twice changes nothing.",
	)
	@PostMapping("/students")
	@PreAuthorize("hasAuthority('MY_STUDENTS_UPDATE')")
	fun addStudent(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: AddOwnStudentRequest): BaseResponse<CenterStudentResponse> =
		ok(people.addStudent(jwt.userId, request))

	@Operation(summary = "Remove a student from my center", description = "Their account and teachers stay.")
	@DeleteMapping("/students/{kind}/{id}")
	@PreAuthorize("hasAuthority('MY_STUDENTS_UPDATE')")
	fun removeStudent(@AuthenticationPrincipal jwt: Jwt, @PathVariable kind: StudentKind, @PathVariable id: UUID): BaseResponse<Void> =
		done { people.removeStudent(jwt.userId, kind, id) }
}
