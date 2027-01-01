package com.elmistr.backend.controllers

import com.elmistr.backend.requests.UpdateCenterStatusRequest
import com.elmistr.backend.enums.Permission
import com.elmistr.backend.requests.SetPasswordRequest
import com.elmistr.backend.responses.BaseResponse
import org.springframework.web.bind.annotation.RequestBody
import jakarta.validation.Valid
import com.elmistr.backend.requests.CreateCenterAccountRequest
import com.elmistr.backend.requests.CenterFilter
import com.elmistr.backend.requests.CreateCenterRequest
import com.elmistr.backend.requests.UpdateCenterRequest
import com.elmistr.backend.responses.CenterOption
import com.elmistr.backend.responses.CenterResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.UserResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.CenterService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import com.elmistr.backend.responses.CenterMediaResponse
import com.elmistr.backend.responses.StudentResponse
import com.elmistr.backend.services.CenterMediaService
import com.elmistr.backend.services.MembershipService
import org.springframework.core.io.Resource
import org.springframework.http.CacheControl
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.multipart.MultipartFile
import java.time.Duration
import java.util.UUID

@Tag(name = "Centers", description = "Sort by `name` (the default), `teacherCount` or `createdAt`.")
@RestController
@RequestMapping("/api/centers")
class CenterController(
	private val centers: CenterService,
	private val media: CenterMediaService,
	private val memberships: MembershipService,
) :
	CrudController<CenterFilter, CreateCenterRequest, UpdateCenterRequest, CenterResponse>(centers) {
	override val access = CrudAccess(Permission.CENTER_READ, Permission.CENTER_CREATE, Permission.CENTER_UPDATE, Permission.CENTER_DELETE)

	@Operation(summary = "Search the centers a teacher can choose", description = "For anyone signed in. `search` matches part of the name or address.")
	@GetMapping("/options")
	@PreAuthorize("isAuthenticated()")
	fun options(
		@RequestParam(required = false) search: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<CenterOption>> = ok(centers.options(search, page, size))

	@Operation(
		summary = "Activate or deactivate a center",
		description = "While it is not active, no teacher or student can be added to it. Those who already belong to it stay, but its accounts cannot sign in until it is active again.",
	)
	@PutMapping("/{id}/status")
	@PreAuthorize("hasAuthority('CENTER_STATUS_UPDATE')")
	fun updateStatus(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: UpdateCenterStatusRequest): BaseResponse<CenterResponse> =
		ok(centers.updateStatus(jwt.userId, id, request.active))

	@Operation(summary = "Delete", description = "Only while no teacher, student or group belongs to it. Also suspends its accounts. Its images and videos can no longer be seen. Otherwise deactivate it.")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('CENTER_DELETE')")
	fun delete(@PathVariable id: UUID): BaseResponse<Void> = done { centers.delete(id) }

	@Operation(summary = "List the teachers of a center", description = "`search` matches part of the name. In order of name.")
	@GetMapping("/{id}/teachers")
	@PreAuthorize("hasAuthority('CENTER_READ') and hasAuthority('USER_READ')")
	fun teachers(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: UUID,
		@RequestParam(required = false) search: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<UserResponse>> = ok(centers.teachers(jwt.userId, id, search, page, size))

	@Operation(summary = "Add a teacher to a center", description = "A teacher can belong to many centers. Adding one twice changes nothing.")
	@PutMapping("/{id}/teachers/{teacherId}")
	@PreAuthorize("hasAuthority('CENTER_TEACHER_UPDATE')")
	fun addTeacher(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable teacherId: UUID): BaseResponse<Void> =
		done { centers.addTeacher(jwt.userId, id, teacherId) }

	@Operation(summary = "Remove a teacher from a center", description = "The teacher's prices are kept.")
	@DeleteMapping("/{id}/teachers/{teacherId}")
	@PreAuthorize("hasAuthority('CENTER_TEACHER_UPDATE')")
	fun removeTeacher(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable teacherId: UUID): BaseResponse<Void> =
		done { centers.removeTeacher(jwt.userId, id, teacherId) }

	@Operation(summary = "List the students of a center", description = "`search` matches part of the name, and `grade` is a code. Users and children, in order of name.")
	@GetMapping("/{id}/students")
	@PreAuthorize("hasAuthority('CENTER_READ') and hasAuthority('MEMBERSHIP_READ')")
	fun students(
		@PathVariable id: UUID,
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) grade: String?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): BaseResponse<PageResponse<StudentResponse>> = ok(memberships.studentsOfCenter(id, search, grade, page, size))

	@Operation(summary = "List the accounts of a center", description = "The people who sign in for it.")
	@GetMapping("/{id}/accounts")
	@PreAuthorize("hasAuthority('CENTER_ACCOUNT_READ')")
	fun accounts(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<List<UserResponse>> = ok(centers.accounts(jwt.userId, id))

	@Operation(
		summary = "Add an account to a center",
		description = "Someone who signs in to see the teachers and students of this center only. Needs an email or a phone number. " +
			"To stop them, suspend the account.",
	)
	@PostMapping("/{id}/accounts")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('CENTER_ACCOUNT_CREATE')")
	fun addAccount(@PathVariable id: UUID, @Valid @RequestBody request: CreateCenterAccountRequest): BaseResponse<UserResponse> =
		ok(centers.addAccount(id, request))

	@Operation(
		summary = "Reset the password of a center account",
		description = "Only for the accounts of this center. Signs them out everywhere, at the latest within 15 minutes.",
	)
	@PutMapping("/{id}/accounts/{accountId}/password")
	@PreAuthorize("hasAuthority('CENTER_ACCOUNT_PASSWORD')")
	fun resetAccountPassword(
		@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @PathVariable accountId: UUID, @Valid @RequestBody request: SetPasswordRequest,
	): BaseResponse<Void> = done { centers.resetAccountPassword(jwt.userId, id, accountId, request.password) }

	@Operation(
		summary = "Add an image or video of a center",
		description = "A JPEG or PNG up to 10 MB, or an MP4 up to 50 MB. A center can have 20 images and 5 videos.",
	)
	@PostMapping("/{id}/media", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('CENTER_MEDIA_UPDATE')")
	fun addMedia(@PathVariable id: UUID, @RequestPart file: MultipartFile): BaseResponse<CenterMediaResponse> = ok(media.upload(id, file, file.size))

	@Operation(summary = "Download an image or video of a center", description = "For anyone signed in. Supports `Range`, so players can skip through a video.")
	@GetMapping("/{id}/media/{mediaId}")
	@PreAuthorize("isAuthenticated()")
	fun readMedia(@PathVariable id: UUID, @PathVariable mediaId: UUID): ResponseEntity<Resource> {
		val content = media.read(id, mediaId)
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(content.type))
			// The file behind an id never changes.
			.cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePrivate())
			.body(content.resource)
	}

	@Operation(summary = "Delete an image or video of a center")
	@DeleteMapping("/{id}/media/{mediaId}")
	@PreAuthorize("hasAuthority('CENTER_MEDIA_UPDATE')")
	fun removeMedia(@PathVariable id: UUID, @PathVariable mediaId: UUID): BaseResponse<Void> = done { media.remove(id, mediaId) }
}
