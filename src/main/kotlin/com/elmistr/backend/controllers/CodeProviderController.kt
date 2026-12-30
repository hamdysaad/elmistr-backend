package com.elmistr.backend.controllers

import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.requests.CodeChannelOrderRequest
import com.elmistr.backend.requests.CodeProviderOrderRequest
import com.elmistr.backend.requests.CodeProviderStatusRequest
import com.elmistr.backend.requests.TestCodeProviderRequest
import com.elmistr.backend.requests.UpdateCodeProviderRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.CodeProviderResponse
import com.elmistr.backend.responses.CodeProviderTestResponse
import com.elmistr.backend.responses.CodeSettingsResponse
import com.elmistr.backend.services.CodeProviderService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.Locale
import java.util.UUID

@Tag(name = "Code providers", description = "The companies that send one-time codes by WhatsApp, SMS and email.")
@RestController
@RequestMapping("/api/code-providers")
class CodeProviderController(private val providers: CodeProviderService) : BaseController() {

	@Operation(
		summary = "List the channels with their providers",
		description = "A code goes by the first channel that is on, with its first provider that is switched on. When that fails the next provider is tried, and then the next channel. " +
			"Email is only used for logging in and resetting a password, because the other codes prove a phone number.",
	)
	@GetMapping
	@PreAuthorize("hasAuthority('CODE_PROVIDER_READ')")
	fun list(): BaseResponse<CodeSettingsResponse> = ok(providers.list())

	@Operation(summary = "Change the order of the channels", description = "Send every channel once, the first to try first.")
	@PutMapping("/channels")
	@PreAuthorize("hasAuthority('CODE_PROVIDER_UPDATE')")
	fun reorderChannels(@Valid @RequestBody request: CodeChannelOrderRequest): BaseResponse<CodeSettingsResponse> =
		ok(providers.reorderChannels(request.channels))

	@Operation(summary = "Switch a channel on or off", description = "Its providers keep their own status.")
	@PutMapping("/channels/{channel}/status")
	@PreAuthorize("hasAuthority('CODE_PROVIDER_UPDATE')")
	fun setChannelActive(@PathVariable channel: OtpChannel, @Valid @RequestBody request: CodeProviderStatusRequest): BaseResponse<CodeSettingsResponse> =
		ok(providers.setChannelActive(channel, request.active))

	@Operation(summary = "Change the order of the providers of a channel", description = "Send every provider of the channel once, the first to try first.")
	@PutMapping("/channels/{channel}/providers")
	@PreAuthorize("hasAuthority('CODE_PROVIDER_UPDATE')")
	fun reorder(@PathVariable channel: OtpChannel, @Valid @RequestBody request: CodeProviderOrderRequest): BaseResponse<CodeSettingsResponse> =
		ok(providers.reorder(channel, request.providers))

	@Operation(summary = "Change the settings of a provider", description = "Fields left out are not changed. An empty secret keeps the saved one.")
	@PatchMapping("/{id}")
	@PreAuthorize("hasAuthority('CODE_PROVIDER_UPDATE')")
	fun update(@PathVariable id: UUID, @Valid @RequestBody request: UpdateCodeProviderRequest): BaseResponse<CodeProviderResponse> =
		ok(providers.update(id, request))

	@Operation(summary = "Switch a provider on or off", description = "Several of a channel can be on. The first is used, and the next one when it fails.")
	@PutMapping("/{id}/status")
	@PreAuthorize("hasAuthority('CODE_PROVIDER_UPDATE')")
	fun setActive(@PathVariable id: UUID, @Valid @RequestBody request: CodeProviderStatusRequest): BaseResponse<CodeProviderResponse> =
		ok(providers.setActive(id, request.active))

	@Operation(summary = "Send a test code", description = "Sends the code 123456 with this provider only, also while it is switched off. The provider may charge for it.")
	@PostMapping("/{id}/test")
	@PreAuthorize("hasAuthority('CODE_PROVIDER_UPDATE')")
	fun test(
		@PathVariable id: UUID,
		@Valid @RequestBody request: TestCodeProviderRequest,
		@Parameter(hidden = true) locale: Locale,
	): BaseResponse<CodeProviderTestResponse> = ok(providers.test(id, request, locale.language))
}
