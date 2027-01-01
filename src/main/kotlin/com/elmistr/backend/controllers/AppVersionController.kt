package com.elmistr.backend.controllers

import com.elmistr.backend.enums.Permission
import com.elmistr.backend.requests.AppVersionFilter
import com.elmistr.backend.requests.CreateAppVersionRequest
import com.elmistr.backend.requests.UpdateAppVersionRequest
import com.elmistr.backend.responses.AppVersionResponse
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.services.AppVersionService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Tag(name = "App versions", description = "For admins: which versions of the apps still work, one for each app and platform. Sort by `app`, `platform` or `updatedAt`.")
@RestController
@RequestMapping("/api/app-versions")
class AppVersionController(private val versions: AppVersionService) :
	CrudController<AppVersionFilter, CreateAppVersionRequest, UpdateAppVersionRequest, AppVersionResponse>(versions) {
	override val access = CrudAccess(Permission.APP_CONFIG_READ, Permission.APP_CONFIG_UPDATE, Permission.APP_CONFIG_UPDATE, Permission.APP_CONFIG_UPDATE)

	@Operation(summary = "Delete", description = "The app is then never told to update.")
	@DeleteMapping("/{id}")
	@PreAuthorize("hasAuthority('APP_CONFIG_UPDATE')")
	fun delete(@PathVariable id: UUID): BaseResponse<Void> = done { versions.delete(id) }
}
