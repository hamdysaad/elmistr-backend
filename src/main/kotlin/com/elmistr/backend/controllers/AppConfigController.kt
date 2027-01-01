package com.elmistr.backend.controllers

import com.elmistr.backend.enums.App
import com.elmistr.backend.enums.DevicePlatform
import com.elmistr.backend.responses.AppConfigResponse
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.services.AppConfigService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(name = "App start")
@RestController
@RequestMapping("/api/app-config")
class AppConfigController(private val config: AppConfigService) : BaseController() {

	@Operation(
		summary = "Ask at the start of an app whether it must update, and get the settings",
		description = "Needs no token. `app` is `TEACHER` or `USER`, which is the parent app. `version` is the one that is installed, such as `1.10.2`; a build number after `+` is ignored. " +
			"When this call fails, let people go on: only `REQUIRED` stops them.",
	)
	@SecurityRequirements
	@GetMapping
	@PreAuthorize("permitAll()")
	fun get(@RequestParam app: App, @RequestParam platform: DevicePlatform, @RequestParam version: String): BaseResponse<AppConfigResponse> = ok(config.get(app, platform, version))
}
