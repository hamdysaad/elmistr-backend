package com.elmistr.backend

import com.elmistr.backend.exceptions.ErrorCode
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.Properties
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LocalizationAndDocsTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper

	private val english = load("messages.properties")
	private val arabic = load("messages_ar.properties")

	private fun load(file: String) = Properties().apply {
		load(checkNotNull(LocalizationAndDocsTests::class.java.classLoader.getResourceAsStream(file)).reader())
	}

	private fun send(method: String, path: String, language: String?, body: String? = null, token: String? = null): MockHttpServletResponse {
		val builder = request(HttpMethod.valueOf(method), path)
		if (language != null) builder.header("Accept-Language", language)
		if (body != null) builder.contentType(MediaType.APPLICATION_JSON).content(body)
		if (token != null) builder.header("Authorization", "Bearer $token")
		return mvc.perform(builder).andReturn().response
	}

	private fun MockHttpServletResponse.json(): JsonNode = json.readTree(getContentAsString(Charsets.UTF_8))

	private fun assertError(status: Int, code: ErrorCode, texts: Properties, response: MockHttpServletResponse): JsonNode {
		val body = response.json()
		assertEquals(status, response.status, "$body")
		unwrap(response.status, body)
		assertEquals(code.name, body["code"].asString())
		assertEquals(texts.getProperty(code.messageKey), body["message"].asString())
		assertEquals(if (texts === arabic) "ar" else "en", response.getHeader("Content-Language"))
		return body
	}

	private fun rootToken() =
		send("POST", "/api/auth/login", null, """{"identifier":"root@test.local","password":"root-password"}""")
			.json()["data"]["tokens"]["accessToken"].asString()

	@Test
	fun `every message exists in both languages`() {
		assertEquals(english.keys, arabic.keys)
		ErrorCode.entries.forEach { assertNotNull(english.getProperty(it.messageKey), "no text for $it") }
		assertTrue(arabic.values.all { text -> (text as String).any { it in '\u0600'..'\u06FF' } })
	}

	@Test
	fun `answers in the requested language and falls back to English`() {
		val login = """{"identifier":"nobody@test.local","password":"wrong"}"""
		for (language in listOf("ar", "ar-EG,ar;q=0.9,en;q=0.8")) {
			assertError(401, ErrorCode.BAD_CREDENTIALS, arabic, send("POST", "/api/auth/login", language, login))
		}
		for (language in listOf("en-US", "fr", null)) {
			assertError(401, ErrorCode.BAD_CREDENTIALS, english, send("POST", "/api/auth/login", language, login))
		}
	}

	@Test
	fun `translates field errors`() {
		val body = """{"firstName":" ","lastName":"${"x".repeat(80)}","phone":"010","code":"1","password":"short","acceptTerms":false}"""
		val errors = assertError(400, ErrorCode.VALIDATION_FAILED, arabic, send("POST", "/api/auth/register/user", "ar", body))["errors"]
		assertEquals(arabic.getProperty("validation.required"), errors["firstName"].asString())
		assertEquals(arabic.getProperty("validation.max").replace("{max}", "75"), errors["lastName"].asString())
		assertEquals(arabic.getProperty("validation.terms"), errors["acceptTerms"].asString())
		assertEquals(arabic.getProperty("validation.password"), errors["password"].asString())
		val inEnglish = send("POST", "/api/auth/register/user", "en", body).json()["errors"]
		assertEquals("must be at most 75 characters", inEnglish["lastName"].asString())
	}

	@Test
	fun `names the field that is missing or has a wrong value`() {
		val missing = send("POST", "/api/auth/login", "ar", """{"identifier":"a@b.test"}""")
		val errors = assertError(400, ErrorCode.VALIDATION_FAILED, arabic, missing)["errors"]
		assertEquals(arabic.getProperty("validation.invalid"), errors["password"].asString())
		val badRole = send("POST", "/api/auth/codes", "en", """{"phone":"01012345678","purpose":"X"}""")
		assertTrue(assertError(400, ErrorCode.VALIDATION_FAILED, english, badRole)["errors"].has("purpose"))
		assertError(400, ErrorCode.MALFORMED_REQUEST, arabic, send("POST", "/api/auth/login", "ar", "{oops"))
	}

	@Test
	fun `translates security and framework errors`() {
		val anonymous = send("GET", "/api/me", "ar")
		assertError(401, ErrorCode.AUTHENTICATION_REQUIRED, arabic, anonymous)
		assertContains(anonymous.getHeader("WWW-Authenticate").orEmpty(), "Bearer")
		assertError(401, ErrorCode.INVALID_ACCESS_TOKEN, arabic, send("GET", "/api/me", "ar", token = "garbage"))

		val email = Unique.email()
		ApiClient(mvc, json).createUser("USER", email).expect(201)
		val parent = send("POST", "/api/auth/login", "ar", """{"identifier":"$email","password":"${ApiClient.PASSWORD}"}""")
			.json()["data"]["tokens"]["accessToken"].asString()
		assertError(403, ErrorCode.ACCESS_DENIED, arabic, send("GET", "/api/users", "ar", token = parent))

		val root = rootToken()
		assertError(404, ErrorCode.NOT_FOUND, arabic, send("GET", "/api/nothing", "ar", token = root))
		assertError(405, ErrorCode.METHOD_NOT_ALLOWED, arabic, send("DELETE", "/api/users", "ar", token = root))
		assertError(400, ErrorCode.INVALID_PARAMETER, arabic, send("GET", "/api/users/abc", "ar", token = root))
		assertError(400, ErrorCode.INVALID_PARAMETER, arabic, send("GET", "/api/users?role=X", "ar", token = root))
	}

	@Test
	fun `the docs page has a box to search for endpoints`() {
		val page = send("GET", "/swagger-ui/swagger-initializer.js", null)
		assertEquals(200, page.status)
		assertTrue(Regex(""""filter"\s*:\s*"?true""").containsMatchIn(page.contentAsString), page.contentAsString)
	}

	@Test
	fun `documents every endpoint without signing in`() {
		assertEquals(200, send("GET", "/swagger-ui/index.html", null).status)
		val api = send("GET", "/v3/api-docs", null).json()
		assertEquals("bearer", api["components"]["securitySchemes"]["bearerAuth"]["scheme"].asString())
		val paths = api["paths"].propertyNames().toSet()
		assertContains(paths, "/api/auth/login")
		assertContains(paths, "/api/roles/{name}/permissions")

		val files = setOf("get /api/me/teacher/files/{id}", "get /api/users/{id}/files/{fileId}", "get /api/centers/{id}/media/{mediaId}", "get /api/teachers/{id}/photo")
		for (path in paths) for ((method, operation) in api["paths"][path].properties()) {
			val name = "$method $path"
			assertTrue(operation.has("summary"), "$name has no summary")
			assertTrue(operation["responses"].has("default"), "$name has no error response")
			val parameters = operation["parameters"].values().map { it["name"].asString() }
			assertContains(parameters, "Accept-Language", name)
			val answer = operation["responses"].properties().single { it.key != "default" }.value["content"]
			assertTrue(name in files || "/BaseResponse" in answer.toString(), "$name does not answer with a BaseResponse: $answer")
			assertFalse("jwt" in parameters, "$name exposes the token as a parameter")
		}
		assertTrue(api["paths"]["/api/auth/login"]["post"]["security"]?.isEmpty ?: false, "login should not need a token")
		val register = api["components"]["schemas"]["RegisterUserRequest"]["required"].values().map { it.asString() }.toSet()
		assertEquals(setOf("firstName", "lastName", "phone", "code", "password", "acceptTerms"), register)
		assertTrue(api["components"]["schemas"].has("BaseResponseVoid"))
		// Generic endpoints must still show their real types.
		val children = api["paths"]["/api/me/children"]
		assertContains(children["post"]["requestBody"].toString(), "CreateChildRequest")
		assertContains(children["post"]["responses"]["201"].toString(), "ChildResponse")
		assertContains(children["get"]["responses"]["200"].toString(), "PageResponseChildResponse")
		val filters = children["get"]["parameters"].values().map { it["name"].asString() }
		assertEquals(setOf("search", "grade", "page", "size", "sort", "Accept-Language"), filters.toSet())
		assertEquals(listOf("/api/auth/login/mobile"), paths.filter { "mobile" in it }, "the apps and the dashboard share all endpoints but the login")
		assertEquals(setOf("identifier", "password", "role", "device"), api["components"]["schemas"]["MobileLoginRequest"]["required"].values().map { it.asString() }.toSet())
	}
}
