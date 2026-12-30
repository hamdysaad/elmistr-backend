package com.elmistr.backend.controllers

import com.elmistr.backend.requests.SlotRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.SeasonSlotResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.SlotService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Tag(name = "Teaching slots", description = "The times when a teacher can teach. List and add them at `/api/me/teacher/seasons/{id}/slots`.")
@RestController
@RequestMapping("/api/me/teacher/slots")
class SlotController(private val slots: SlotService) : BaseController() {

	@Operation(summary = "Change the time of a slot", description = "Also moves the group that meets then. Sessions that were held keep their time.")
	@PutMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun update(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID, @Valid @RequestBody request: SlotRequest): BaseResponse<SeasonSlotResponse> =
		ok(slots.update(jwt.userId, id, request))

	@Operation(summary = "Delete a free slot", description = "One that a group uses must be taken out of the group first.")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('MY_SEASONS_UPDATE')")
	fun delete(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID): BaseResponse<Void> = done { slots.delete(jwt.userId, id) }
}
