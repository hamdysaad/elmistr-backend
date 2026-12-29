package com.elmistr.backend.controllers

import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.Permission
import com.elmistr.backend.requests.ChildFilter
import com.elmistr.backend.requests.CreateChildRequest
import com.elmistr.backend.requests.UpdateChildRequest
import com.elmistr.backend.responses.ChildResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.ChildService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import com.elmistr.backend.responses.MembershipsResponse
import com.elmistr.backend.services.MembershipService
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping

/** A user's own children. */
@Tag(name = "My children", description = "Only for the `USER` role. Sort by `name` or `createdAt` (the default).")
@RestController
@RequestMapping("/api/me/children")
class MyChildrenController(private val children: ChildService, private val memberships: MembershipService) :
	CrudController<ChildFilter, CreateChildRequest, UpdateChildRequest, ChildResponse>(children) {
	override val access = CrudAccess(Permission.MY_CHILDREN_READ, Permission.MY_CHILDREN_CREATE, Permission.MY_CHILDREN_UPDATE, Permission.MY_CHILDREN_DELETE, RoleName.USER)

	@Operation(summary = "Remove a child")
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasRole('USER') and hasAuthority('MY_CHILDREN_DELETE')")
	fun remove(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long) = children.remove(jwt.userId, id)

	@Operation(summary = "List the teachers and centers my child learns with")
	@GetMapping("/{id}/memberships")
	@PreAuthorize("hasRole('USER') and hasAuthority('MY_MEMBERSHIPS_READ')")
	fun memberships(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long): MembershipsResponse = memberships.ofOwnChild(jwt.userId, id)
}
