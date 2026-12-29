package com.elmistr.backend.controllers

import com.elmistr.backend.enums.TeacherFileKind
import com.elmistr.backend.requests.TeacherReviewRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.TeacherFileResponse
import com.elmistr.backend.responses.UserResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.TeacherReviewService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import java.util.UUID

@Tag(name = "Teacher photo and ID")
@RestController
@RequestMapping("/api/me/teacher")
class TeacherReviewController(private val reviews: TeacherReviewService) : BaseController() {

	@Operation(summary = "List my photo, ID and certificates")
	@GetMapping("/files")
	@PreAuthorize("hasAuthority('MY_DOCUMENTS_READ')")
	fun list(@AuthenticationPrincipal jwt: Jwt): BaseResponse<List<TeacherFileResponse>> = ok(reviews.list(jwt.userId))

	@Operation(
		summary = "Upload my photo, a side of my ID or a certificate",
		description = "JPEG or PNG up to 10 MB; a certificate can also be a PDF. A new photo or ID replaces the old one, " +
			"and up to five certificates are kept. After approval a checked ID cannot change, and new certificates wait for an admin to check them. " +
			"Changing the ID or certificates during a review means sending it again.",
	)
	@PostMapping("/files", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('MY_DOCUMENTS_UPDATE')")
	fun upload(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam kind: TeacherFileKind,
		@RequestPart file: MultipartFile,
	): BaseResponse<TeacherFileResponse> = ok(reviews.upload(jwt.userId, kind, file.bytes))

	@Operation(summary = "Download one of my files")
	@GetMapping("/files/{id}")
	@PreAuthorize("hasAuthority('MY_DOCUMENTS_READ')")
	fun read(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): ResponseEntity<ByteArray> =
		file(reviews.read(jwt.userId, id))

	@Operation(summary = "Remove a certificate", description = "The photo and ID can only be replaced.")
	@DeleteMapping("/files/{id}")
	@PreAuthorize("hasAuthority('MY_DOCUMENTS_UPDATE')")
	fun remove(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<Void> = done { reviews.removeCertificate(jwt.userId, id) }

	@Operation(
		summary = "Send my account for review",
		description = "Needs a photo and both sides of the ID; a certificate is optional. Sets `reviewRequestedAt` on the account.",
	)
	@PostMapping("/review")
	@PreAuthorize("hasAuthority('MY_DOCUMENTS_UPDATE')")
	fun requestReview(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: TeacherReviewRequest): BaseResponse<UserResponse> =
		ok(reviews.requestReview(jwt.userId, request))
}
