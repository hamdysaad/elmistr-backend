package com.elmistr.backend

import com.elmistr.backend.services.VersionNumber
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The versions of the apps and their settings. Each test removes what it added, because the apps see all of it. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AppConfigTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper

	private val api by lazy { ApiClient(mvc, json) }

	private fun signIn(role: String): String {
		val email = Unique.email()
		api.createUser(role, email).expect(201)
		return api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
	}

	private fun start(version: String, app: String = "TEACHER", platform: String = "ANDROID"): JsonNode =
		api.call("GET", "/api/app-config?app=$app&platform=$platform&version=$version").expect(200).body!!

	private fun update(version: String, app: String = "TEACHER", platform: String = "ANDROID") = start(version, app, platform)["update"].asString()

	private fun changes(kind: String, id: Any, token: String) = api.call("GET", "/api/audit/$kind/$id/log", token = token).expect(200).body!!["items"].values().toList()

	@Test
	fun `compares versions part by part`() {
		fun version(text: String) = assertNotNull(VersionNumber.of(text), text)
		assertTrue(version("3.10") > version("3.9"))
		assertTrue(version("10.0") > version("9.9.9"))
		assertTrue(version("1.0.1") > version("1"))
		assertEquals(0, version("3.1").compareTo(version("3.1.0")))
		assertEquals(0, version("1.4.0+27").compareTo(version("1.4.0")))
		assertEquals(0, version("1.4.0 27").compareTo(version("1.4.0")))
		assertEquals(0, version("2.0-beta").compareTo(version("2.0")))
		for (wrong in listOf("", "v1", "1.", ".1", "1..2", "1.2.3.4.5", "1234567", "1,2")) assertNull(VersionNumber.of(wrong), wrong)
	}

	@Test
	fun `an admin adds, changes and deletes the version of an app`() {
		val admin = signIn("ADMIN")
		assertEquals("NONE", update("0.1"), "an app without a version is never told to update")
		val request = mapOf("app" to "TEACHER", "platform" to "ANDROID", "minimumVersion" to "3.9", "latestVersion" to "3.10.1", "storeUrl" to " https://play.google.com/store/apps/details?id=teacher ")
		for (bad in listOf(request + ("minimumVersion" to "v3"), request + ("latestVersion" to ""), request - "latestVersion", request + ("storeUrl" to "javascript:alert(1)"), request - "app")) {
			api.call("POST", "/api/app-versions", bad, admin).expect(400, "VALIDATION_FAILED")
		}
		api.call("POST", "/api/app-versions", request + ("minimumVersion" to "3.11"), admin).expect(400, "APP_VERSION_ORDER")

		val made = api.call("POST", "/api/app-versions", request, admin).expect(201).body!!
		val path = "/api/app-versions/${made["id"].uuid()}"
		api.call("POST", "/api/app-versions", request - "storeUrl", admin).expect(409, "APP_VERSION_EXISTS")
		assertEquals(listOf("REQUIRED", "SUGGESTED", "SUGGESTED", "NONE", "NONE", "NONE"), listOf("3.8.9", "3.9", "3.10", "3.10.1", "3.10.1+52", "4").map(::update))
		assertEquals("https://play.google.com/store/apps/details?id=teacher", start("3.8")["storeUrl"].asString())
		assertEquals("3.10.1", start("3.8")["latestVersion"].asString())
		// Only for this app on this platform.
		assertEquals(listOf("NONE", "NONE"), listOf(update("1.0", app = "USER"), update("1.0", platform = "IOS")))

		api.call("PATCH", path, mapOf("minimumVersion" to "4.0"), admin).expect(400, "APP_VERSION_ORDER")
		assertEquals("SUGGESTED", update("3.9"), "a refused change was saved")
		val changed = api.call("PATCH", path, mapOf("minimumVersion" to "3.10", "storeUrl" to ""), admin).expect(200).body!!
		assertEquals(listOf("3.10", "3.10.1"), listOf("minimumVersion", "latestVersion").map { changed[it].asString() })
		assertTrue(changed["storeUrl"].isNull)
		assertEquals("REQUIRED", update("3.9"))

		fun found(query: String) = api.call("GET", "/api/app-versions?$query", token = admin).expect(200).body!!["totalItems"].asInt()
		assertEquals(listOf(1, 0), listOf(found("app=TEACHER&platform=ANDROID"), found("platform=IOS")))
		val logged = changes("APP_VERSION", made["id"].uuid(), admin)
		assertEquals(listOf("UPDATED", "CREATED"), logged.map { it["action"].asString() })
		assertEquals(setOf("minimumVersion", "storeUrl"), logged[0]["changes"].values().map { it["field"].asString() }.toSet())

		api.call("DELETE", path, token = admin).expect(200)
		api.call("DELETE", path, token = admin).expect(404, "APP_VERSION_NOT_FOUND")
		api.call("GET", path, token = admin).expect(404, "APP_VERSION_NOT_FOUND")
		assertEquals("NONE", update("0.1"))
		assertEquals("DELETED", changes("APP_VERSION", made["id"].uuid(), admin).first()["action"].asString())
	}

	@Test
	fun `an app says which it is`() {
		for (wrong in listOf("app=TEACHER&platform=ANDROID", "app=ADMIN&platform=IOS&version=1", "app=USER&platform=WINDOWS&version=1")) {
			api.call("GET", "/api/app-config?$wrong").expect(400)
		}
		val reply = api.call("GET", "/api/app-config?app=USER&platform=IOS&version=new").expect(400, "VALIDATION_FAILED").body!!
		assertEquals("must be numbers with dots between them, such as 1.10.2", reply["errors"]["version"].asString())
	}

	@Test
	fun `an admin adds, changes and deletes a setting, and the apps get only theirs`() {
		val admin = signIn("ADMIN")
		val request = mapOf("name" to "maintenance", "enabled" to true, "value" to " Back at 5 pm ", "description" to "Shows a message instead of the app", "forApps" to true)
		for (bad in listOf(request + ("name" to "two words"), request + ("name" to ""), request + ("value" to "x".repeat(501)), request - "enabled", request - "name")) {
			api.call("POST", "/api/app-settings", bad, admin).expect(400, "VALIDATION_FAILED")
		}
		val id = api.call("POST", "/api/app-settings", request, admin).expect(201).body!!["id"].uuid()
		val hidden = api.call("POST", "/api/app-settings", mapOf("name" to "onlyForAdmins", "enabled" to false, "forApps" to false), admin).expect(201).body!!["id"].uuid()
		api.call("POST", "/api/app-settings", request, admin).expect(409, "APP_SETTING_EXISTS")

		val settings = start("1")["settings"]
		assertEquals(setOf("maintenance"), settings.propertyNames().toSet())
		assertEquals(setOf("enabled", "value"), settings["maintenance"].propertyNames().toSet())
		assertEquals("Back at 5 pm", settings["maintenance"]["value"].asString())

		api.call("PATCH", "/api/app-settings/$id", mapOf("enabled" to false, "value" to ""), admin).expect(200)
		val off = start("1")["settings"]["maintenance"]
		assertFalse(off["enabled"].asBoolean())
		assertTrue(off["value"].isNull)
		val kept = api.call("GET", "/api/app-settings/$id", token = admin).expect(200).body!!
		assertEquals(listOf("maintenance", "Shows a message instead of the app"), listOf("name", "description").map { kept[it].asString() })
		assertEquals(setOf("enabled", "value"), changes("APP_SETTING", id, admin).first()["changes"].values().map { it["field"].asString() }.toSet())

		fun names(query: String) = api.call("GET", "/api/app-settings?$query", token = admin).expect(200).body!!["items"].values().map { it["name"].asString() }
		assertEquals(listOf("maintenance", "onlyForAdmins"), names("enabled=false"))
		assertEquals(listOf("onlyForAdmins", "maintenance"), names("sort=name,desc"))
		assertEquals(listOf("maintenance"), names("search=MESSAGE"))

		api.call("PATCH", "/api/app-settings/$id", mapOf("forApps" to false), admin).expect(200)
		assertEquals(0, start("1")["settings"].size())
		for (setting in listOf(id, hidden)) api.call("DELETE", "/api/app-settings/$setting", token = admin).expect(200)
		api.call("DELETE", "/api/app-settings/$id", token = admin).expect(404, "APP_SETTING_NOT_FOUND")
		assertEquals(emptyList(), names(""))
	}

	@Test
	fun `only admins manage versions and settings`() {
		for (token in listOf(signIn("USER"), signIn("TEACHER"))) for (list in listOf("app-versions", "app-settings")) {
			api.call("GET", "/api/$list", token = token).expect(403)
			api.call("DELETE", "/api/$list/$UNKNOWN", token = token).expect(403)
		}
		api.call("GET", "/api/app-settings").expect(401)
	}
}
