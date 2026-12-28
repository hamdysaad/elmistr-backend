package com.elmistr.backend.controllers

import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.requests.CreateUserRequest
import com.elmistr.backend.requests.UpdateRolesRequest
import com.elmistr.backend.requests.UpdateStatusRequest
import com.elmistr.backend.requests.UpdateUserRequest
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.UserResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.UserService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Users")
@RestController
@RequestMapping("/api/users")
class UserController(private val userService: UserService) {

	@Operation(summary = "Search users", description = "`search` matches part of the name, email or phone number. Needs `USER_READ`.")
	@GetMapping
	@PreAuthorize("hasAuthority('USER_READ')")
	fun search(
		@RequestParam(required = false) search: String?,
		@RequestParam(required = false) role: RoleName?,
		@RequestParam(required = false) status: UserStatus?,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
	): PageResponse<UserResponse> = userService.search(search, role, status, page, size)

	@Operation(summary = "Get a user", description = "Needs `USER_READ`.")
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority('USER_READ')")
	fun get(@PathVariable id: Long): UserResponse = userService.get(id)

	@Operation(summary = "Create a user", description = "Needs `USER_CREATE`. Only a super admin can create admins.")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('USER_CREATE')")
	fun create(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: CreateUserRequest): UserResponse =
		userService.createByAdmin(jwt.userId, request)

	@Operation(summary = "Update a user", description = "Needs `USER_UPDATE`. Fields left out are not changed.")
	@PatchMapping("/{id}")
	@PreAuthorize("hasAuthority('USER_UPDATE')")
	fun update(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: Long,
		@Valid @RequestBody request: UpdateUserRequest,
	): UserResponse = userService.updateByAdmin(jwt.userId, id, request)

	@Operation(summary = "Approve, suspend or reactivate a user", description = "Needs `USER_STATUS_UPDATE`.")
	@PutMapping("/{id}/status")
	@PreAuthorize("hasAuthority('USER_STATUS_UPDATE')")
	fun updateStatus(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: Long,
		@Valid @RequestBody request: UpdateStatusRequest,
	): UserResponse = userService.updateStatus(jwt.userId, id, request.status)

	@Operation(summary = "Replace the roles of a user", description = "Needs `USER_ROLE_ASSIGN`.")
	@PutMapping("/{id}/roles")
	@PreAuthorize("hasAuthority('USER_ROLE_ASSIGN')")
	fun updateRoles(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable id: Long,
		@Valid @RequestBody request: UpdateRolesRequest,
	): UserResponse = userService.updateRoles(jwt.userId, id, request.roles)
}
