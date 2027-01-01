package com.elmistr.backend

import org.springframework.transaction.annotation.Transactional
import org.springframework.jdbc.core.JdbcTemplate
import com.elmistr.backend.enums.Permission
import com.elmistr.backend.config.requiredPermissions
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.core.annotation.AnnotatedElementUtils
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.web.method.HandlerMethod
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Goes through every endpoint there is, so a new one without a rule fails here. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthorizationTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	@Autowired @Qualifier("requestMappingHandlerMapping") lateinit var mappings: RequestMappingHandlerMapping
	private val api by lazy { ApiClient(mvc, json) }

	private class Endpoint(val method: String, val path: String, val handler: HandlerMethod) {
		val name = "$method $path"
		/** No such record, so nothing changes even if a rule is missing. */
		val url = path.replace("{kind}", "CHILD").replace(Regex("\\{[^}]+}"), "$UNKNOWN")
	}
	private val endpoints by lazy {
		mappings.handlerMethods.filterValues { it.beanType.packageName.startsWith("com.elmistr") }.flatMap { (info, handler) ->
			info.methodsCondition.methods.flatMap { method -> info.patternValues.map { Endpoint(method.name, it, handler) } }
		}.also { assertTrue(it.size > 60, "found only ${it.size}") }
	}
	private fun isPublic(endpoint: Endpoint) = endpoint.path.startsWith("/api/auth/") || endpoint.name in setOf("GET /api/subjects/options", "GET /api/app-config", "POST /api/payments/callbacks/{gateway}", "POST /api/store-notifications/{type}/{key}")

	@Test
	fun `every endpoint says who may use it`() {
		// Looked up where the method is written, as Spring does: a rule on a subclass is ignored for inherited endpoints.
		val missing = endpoints.filterNot {
			AnnotatedElementUtils.hasAnnotation(it.handler.method, PreAuthorize::class.java) ||
				AnnotatedElementUtils.hasAnnotation(it.handler.method.declaringClass, PreAuthorize::class.java)
		}
		assertEquals(emptyList(), missing.map { it.name })
	}

	@Test
	fun `only signing in, choosing subjects and starting an app work without a token`() {
		val open = endpoints.filter { api.call(it.method, it.url, emptyMap<String, Any>().takeIf { _ -> it.method != "GET" }).status != 401 }
		assertEquals(endpoints.filter(::isPublic).map { it.name }.toSet() - open.map { it.name }.toSet(), emptySet())
		assertEquals(emptySet(), open.filterNot(::isPublic).map { it.name }.toSet())
	}

	@Test
	fun `users, teachers and centers reach nothing that is for admins`() {
		val own = setOf("GET /api/grades/options", "GET /api/centers/options", "GET /api/centers/{id}/media/{mediaId}")
		// Finding a teacher is for users, see TeacherSearchTests.
		val admin = endpoints.filterNot { isPublic(it) || it.path.startsWith("/api/teachers") || it.path == "/api/me" || it.path.startsWith("/api/me/") || it.name in own }
		for (role in listOf("USER", "TEACHER", "CENTER")) {
			val email = Unique.email()
			if (role == "CENTER") api.createCenterAccount(api.createCenter("Rules"), email).expect(201) else api.createUser(role, email).expect(201)
			val token = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
			for (endpoint in admin) {
				val status = api.call(endpoint.method, endpoint.url, emptyMap<String, Any>().takeIf { endpoint.method != "GET" }, token).status
				// A request that cannot be read is refused before the rule is checked, and also changes nothing.
				assertTrue(status == 403 || (endpoint.method in setOf("POST", "PUT", "PATCH") && status in setOf(400, 415)), "$role ${endpoint.name}: $status")
			}
		}
	}

	@Test
	fun `rules check permissions and never roles`() {
		val byRole = endpoints.filter { endpoint ->
			listOf(endpoint.handler.method, endpoint.handler.method.declaringClass)
				.any { "Role" in AnnotatedElementUtils.findMergedAnnotation(it, PreAuthorize::class.java)?.value.orEmpty() }
		}
		assertEquals(emptyList(), byRole.map { it.name })
	}

	/** What anyone signed in may do: use their own account, and read what they choose from. */
	private fun needsNoPermission(endpoint: Endpoint) = isPublic(endpoint) || endpoint.path == "/api/me" ||
		listOf("phone", "password", "devices", "social-accounts").any { endpoint.path.startsWith("/api/me/$it") } ||
		endpoint.name in setOf("GET /api/grades/options", "GET /api/centers/options", "GET /api/centers/{id}/media/{mediaId}")

	@Test
	fun `every endpoint needs a permission and every permission is used`() {
		assertEquals(emptyList(), endpoints.filter { it.handler.requiredPermissions().isEmpty() != needsNoPermission(it) }.map { it.name })
		assertEquals(Permission.entries.map { it.name }.toSet(), endpoints.flatMap { it.handler.requiredPermissions() }.toSet())
	}

	@Test
	@Transactional // Rolled back, so the other tests keep their permissions.
	fun `a role without permissions can only use its own account`() {
		val center = api.createCenter("No Permissions")
		db.update("delete from role_permissions")
		val tokens = listOf("ADMIN", "USER", "TEACHER", "CENTER").associateWith { role ->
			val email = Unique.email()
			if (role == "CENTER") api.createCenterAccount(center, email).expect(201) else api.createUser(role, email).expect(201)
			api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
		}
		for ((role, token) in tokens) for (endpoint in endpoints.filterNot(::needsNoPermission)) {
			val status = api.call(endpoint.method, endpoint.url, emptyMap<String, Any>().takeIf { endpoint.method != "GET" }, token).status
			assertTrue(status == 403 || (endpoint.method in setOf("POST", "PUT", "PATCH") && status in setOf(400, 415)) || "{kind}" in endpoint.path, "$role ${endpoint.name}: $status")
		}
		for (token in tokens.values) api.call("GET", "/api/me", token = token).expect(200)
	}

	@Test
	fun `one permission does not give another`() {
		val email = Unique.email()
		api.createUser("ADMIN", email).expect(201)
		fun admin() = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
		val root = api.root()
		val center = api.createCenter("One Permission", root)
		val before = api.call("GET", "/api/roles", token = root).body!!.values().single { it["name"].asString() == "ADMIN" }["permissions"].values().map { it.asString() }
		fun allow(permissions: List<String>) = api.call("PUT", "/api/roles/ADMIN/permissions", mapOf("permissions" to permissions), root).expect(200)
		try {
			allow(before - "CENTER_STATUS_UPDATE" - "CENTER_DELETE")
			val token = admin()
			api.call("GET", "/api/centers/$center", token = token).expect(200)
			api.call("PATCH", "/api/centers/$center", mapOf("name" to "Renamed"), token).expect(200)
			api.call("PUT", "/api/centers/$center/status", mapOf("active" to false), token).expect(403)
			api.call("DELETE", "/api/centers/$center", token = token).expect(403)
			// Takes effect without signing in again.
			allow(listOf("CENTER_STATUS_UPDATE"))
			api.call("PUT", "/api/centers/$center/status", mapOf("active" to false), token).expect(200)
			api.call("GET", "/api/centers/$center", token = token).expect(403)
		} finally {
			allow(before)
		}
	}
}
