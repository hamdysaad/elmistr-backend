package com.elmistr.backend.controllers

import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.Permission
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.security.userId
import com.elmistr.backend.services.CrudService
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import org.springdoc.core.annotations.ParameterObject
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus

const val PAGING = "`page` starts at 0 and `size` is at most 100. `sort` is a field name, optionally followed by " +
	"`,asc` or `,desc`, such as `createdAt,desc`."

/** What each kind of request needs, and also the [role] when it is about a person's own data. */
class CrudAccess(read: Permission, create: Permission, update: Permission, delete: Permission, role: RoleName? = null) {
	val read = read.name
	val create = create.name
	val update = update.name
	val delete = delete.name
	val role = role?.name
}

/** For the rules of inherited endpoints, which must be written where the endpoint is. */
const val CRUD_ROLE = "(this.access.role == null or hasRole(this.access.role))"

/**
 * The endpoints for a [CrudService]. Each controller says who may use them in [access].
 *
 * A `@PreAuthorize` on the controller itself would not work: Spring ignores it for endpoints inherited
 * from here. The endpoints must also stay `open`, because Spring cannot check access to a final method.
 */
abstract class CrudController<Filter : Any, Create : Any, Update : Any, Response : Any>(
	private val service: CrudService<*, Filter, Create, Update, Response>,
) : BaseController() {
	abstract val access: CrudAccess

	@Operation(summary = "List, one page at a time", description = PAGING)
	@GetMapping
	@PreAuthorize("hasAuthority(this.access.read) and $CRUD_ROLE")
	open fun list(
		@AuthenticationPrincipal jwt: Jwt,
		@ParameterObject @Valid @ModelAttribute filter: Filter,
		@RequestParam(defaultValue = "0") page: Int,
		@RequestParam(defaultValue = "20") size: Int,
		@RequestParam(required = false) sort: String?,
	): PageResponse<Response> = service.list(jwt.userId, filter, page, size, sort)

	@Operation(summary = "Get one")
	@GetMapping("/{id}")
	@PreAuthorize("hasAuthority(this.access.read) and $CRUD_ROLE")
	open fun get(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long): Response = service.get(jwt.userId, id)

	@Operation(summary = "Create")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority(this.access.create) and $CRUD_ROLE")
	open fun create(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody request: Create): Response =
		service.create(jwt.userId, request)

	@Operation(summary = "Update", description = "Fields left out are not changed.")
	@PatchMapping("/{id}")
	@PreAuthorize("hasAuthority(this.access.update) and $CRUD_ROLE")
	open fun update(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long, @Valid @RequestBody request: Update): Response =
		service.update(jwt.userId, id, request)
}
