package com.elmistr.backend.controllers

import com.elmistr.backend.enums.Permission
import com.elmistr.backend.requests.AppSettingFilter
import com.elmistr.backend.requests.CreateAppSettingRequest
import com.elmistr.backend.requests.UpdateAppSettingRequest
import com.elmistr.backend.responses.AppSettingResponse
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.services.AppSettingService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Tag(name = "App settings", description = "For admins: switches and short texts that change without a new version of anything. Never put a password or key here. Sort by `name` (the default) or `updatedAt`.")
@RestController
@RequestMapping("/api/app-settings")
class AppSettingController(private val settings: AppSettingService) :
	CrudController<AppSettingFilter, CreateAppSettingRequest, UpdateAppSettingRequest, AppSettingResponse>(settings) {
	override val access = CrudAccess(Permission.APP_CONFIG_READ, Permission.APP_CONFIG_UPDATE, Permission.APP_CONFIG_UPDATE, Permission.APP_CONFIG_UPDATE)

	@Operation(summary = "Delete", description = "An app that looks for it then uses its own default.")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('APP_CONFIG_UPDATE')")
	fun delete(@PathVariable id: UUID): BaseResponse<Void> = done { settings.delete(id) }
}
