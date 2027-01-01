package com.elmistr.backend.controllers

import com.elmistr.backend.enums.SessionStatus
import com.elmistr.backend.requests.AttendanceRequest
import com.elmistr.backend.requests.BehaviorRequest
import com.elmistr.backend.requests.HomeworkRequest
import com.elmistr.backend.requests.QuizRequest
import com.elmistr.backend.requests.ReportRequest
import com.elmistr.backend.requests.StartSessionRequest
import com.elmistr.backend.responses.AttendanceResponse
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.SessionDetailsResponse
import com.elmistr.backend.responses.SessionResponse
import com.elmistr.backend.responses.TodaySessionResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.GroupSessionService
import com.elmistr.backend.services.SessionFilter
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
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.util.UUID

@Tag(
	name = "Teaching sessions",
	description = "The lessons of a teacher's groups. The teacher starts one on the day of a slot, takes attendance, notes quiz marks and behavior, sends a report to the parents and ends it.",
)
@RestController
@RequestMapping("/api/me/teacher")
class SessionController(private val sessions: GroupSessionService) : BaseController() {

	@Operation(
		summary = "List my sessions of today",
		description = "Every slot of today in order of time. `session` is null until it is started. Also has a session that is still running since another day.",
	)
	@GetMapping("/sessions/today")
	@PreAuthorize("hasAuthority('MY_SESSIONS_READ')")
	fun today(@AuthenticationPrincipal jwt: Jwt): BaseResponse<List<TodaySessionResponse>> = ok(sessions.today(jwt.userId))

	@Operation(summary = "List my sessions", description = "Those that were started, the latest first, also of seasons that have ended. `search` matches part of the name of the group. `from` and `to` are the first and last day.")
	@GetMapping("/sessions")
	@PreAuthorize("hasAuthority('MY_SESSIONS_READ')")
	fun list(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(required = false) seasonId: UUID?,
		@RequestParam(required = false) groupId: UUID?,
		@RequestParam(required = false) status: SessionStatus?,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) grade: String?,
		@RequestParam(required = false) from: LocalDate?,
		@RequestParam(required = false) to: LocalDate?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<SessionResponse>> = ok(sessions.list(jwt.userId, SessionFilter(seasonId, groupId, status, search, grade, from, to), page, size, byTeacher = true))

	@Operation(summary = "Get a session with its students", description = "Their names and prices are those of the day of the session.")
	@GetMapping("/sessions/{id}")
	@PreAuthorize("hasAuthority('MY_SESSIONS_READ')")
	fun get(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<SessionDetailsResponse> =
		ok(sessions.get(jwt.userId, id, byTeacher = true))

	@Operation(
		summary = "Start a session",
		description = "`startTime` is that of one of the group's slots of today. Everyone in the group is expected. Only one session can be running, and " +
			"each slot can be started once a day. `SESSION_RUNNING` names the group whose session must be ended first. Only for approved teachers.",
	)
	@PostMapping("/groups/{id}/sessions")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun start(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: StartSessionRequest): BaseResponse<SessionDetailsResponse> =
		ok(sessions.start(jwt.userId, id, request))

	@Operation(
		summary = "Take attendance",
		description = "Can be corrected as often as needed, also after the session has ended, until the season ends. Students left out are not changed. " +
			"Someone who joined the group after the start is added while the session is running.",
	)
	@PutMapping("/sessions/{id}/attendance")
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun takeAttendance(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: AttendanceRequest): BaseResponse<SessionDetailsResponse> =
		ok(sessions.takeAttendance(jwt.userId, id, request))

	@Operation(
		summary = "Save the quiz marks of a session",
		description = "Out of 10. Can be corrected like the attendance. Students left out are not changed, and a null `mark` removes one.",
	)
	@PutMapping("/sessions/{id}/quiz")
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun markQuiz(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: QuizRequest): BaseResponse<SessionDetailsResponse> =
		ok(sessions.markQuiz(jwt.userId, id, request))

	@Operation(
		summary = "Save the behavior in a session",
		description = "Can be corrected like the attendance. Students left out are not changed, and a null `behavior` removes it. The `note` is for the parent, who sees it with the report.",
	)
	@PutMapping("/sessions/{id}/behavior")
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun noteBehavior(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: BehaviorRequest): BaseResponse<SessionDetailsResponse> =
		ok(sessions.noteBehavior(jwt.userId, id, request))

	@Operation(
		summary = "Save who did the homework",
		description = "Of the homework that the students had for this session. The new homework is in the report. Can be corrected like the attendance. Students left out " +
			"are not changed, and a null `status` removes it. The `note` is for the parent, who sees both with the report.",
	)
	@PutMapping("/sessions/{id}/homework")
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun checkHomework(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: HomeworkRequest): BaseResponse<SessionDetailsResponse> =
		ok(sessions.checkHomework(jwt.userId, id, request))

	@Operation(
		summary = "Send the report of a session to the parents",
		description = "From then on each parent sees the topic, the homework, and the mark, behavior, homework status and notes of their own child. Sending it again corrects it. " +
			"It does not end the session, and no message is sent to the phone yet.",
	)
	@PutMapping("/sessions/{id}/report")
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun sendReport(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: ReportRequest): BaseResponse<SessionDetailsResponse> =
		ok(sessions.sendReport(jwt.userId, id, request))

	@Operation(summary = "End a session", description = "Needs the attendance of every student. Everything in it can still be corrected until the season ends.")
	@PostMapping("/sessions/{id}/end")
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun end(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<SessionDetailsResponse> = ok(sessions.end(jwt.userId, id))

	@Operation(summary = "Cancel a session started by mistake", description = "Only while it is running. The slot can then be started again.")
	@DeleteMapping("/sessions/{id}")
	@PreAuthorize("hasAuthority('MY_SESSIONS_UPDATE')")
	fun cancel(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<Void> = done { sessions.cancel(jwt.userId, id) }

	@Operation(
		summary = "Get the attendance of a student",
		description = "Only in my sessions, the latest first, with the totals, marks, behavior and reports. `studentId` is of the user or child. Empty for someone who was in none.",
	)
	@GetMapping("/students/{studentId}/attendance")
	@PreAuthorize("hasAuthority('MY_SESSIONS_READ')")
	fun attendance(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable studentId: UUID,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<AttendanceResponse> = ok(sessions.ofTeachersStudent(jwt.userId, studentId, page, size))
}
