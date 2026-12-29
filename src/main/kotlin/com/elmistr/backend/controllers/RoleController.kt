package com.elmistr.backend.controllers

import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.requests.UpdateRolePermissionsRequest
import com.elmistr.backend.responses.BaseResponse
import com.elmistr.backend.responses.RoleResponse
import com.elmistr.backend.services.RoleService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Roles")
@RestController
@RequestMapping("/api/roles")
class RoleController(private val roleService: RoleService) : BaseController() {

	@Operation(summary = "List roles and their permissions")
	@GetMapping
	@PreAuthorize("hasAuthority('ROLE_READ')")
	fun list(): BaseResponse<List<RoleResponse>> = ok(roleService.list())

	@Operation(summary = "Replace the permissions of a role")
	@PutMapping("/{name}/permissions")
	@PreAuthorize("hasAuthority('ROLE_UPDATE')")
	fun updatePermissions(
		@PathVariable name: RoleName,
		@Valid @RequestBody request: UpdateRolePermissionsRequest,
	): BaseResponse<RoleResponse> = ok(roleService.updatePermissions(name, request.permissions))
}
