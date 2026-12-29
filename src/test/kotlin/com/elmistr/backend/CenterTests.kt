package com.elmistr.backend

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CenterTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	private val api by lazy { ApiClient(mvc, json) }
	private val place = mapOf("lat" to 30.0444, "lng" to 31.2357)
	private val admin by lazy { signIn("ADMIN").second }

	private fun signIn(role: String): Pair<UUID, String> {
		val email = Unique.email()
		val id = api.createUser(role, email).expect(201).userId
		return id to api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
	}
	private fun create(name: String, address: String = "1 Test Street"): UUID =
		api.call("POST", "/api/centers", mapOf("name" to name, "address" to address) + place, admin).expect(201).body!!["id"].uuid()
	private fun names(path: String, token: String) = api.call("GET", path, token = token).expect(200).body!!["items"].values().map { it["name"].asString() }

	@Test
	fun `admins manage centers`() {
		val id = create(" Crud Center ", " 5 Crud Street ")
		val center = api.call("GET", "/api/centers/$id", token = admin).expect(200).body!!
		assertEquals("Crud Center|5 Crud Street|true|0", listOf("name", "address", "active", "teacherCount").joinToString("|") { center[it].asString() })
		create("Crud Annex", "Elsewhere")
		assertEquals(listOf("Crud Annex", "Crud Center"), names("/api/centers?search=crud", admin))
		assertEquals(listOf("Crud Center"), names("/api/centers?search=crud street", admin))
		api.call("GET", "/api/centers?sort=address", token = admin).expect(400, "INVALID_SORT")
		api.call("POST", "/api/centers", mapOf("name" to " ", "address" to "x") + place, admin).expect(400, "VALIDATION_FAILED")
		api.call("PATCH", "/api/centers/$id", mapOf("address" to " "), admin).expect(400, "VALIDATION_FAILED")

		val changed = api.call("PATCH", "/api/centers/$id", mapOf("name" to "Crud Main"), admin).expect(200).body!!
		api.call("PUT", "/api/centers/$id/status", mapOf("active" to false), admin).expect(200).let { assertEquals("false", it.body!!["active"].asString()) }
		api.call("PUT", "/api/centers/$id/status", emptyMap<String, Any>(), admin).expect(400)
		assertEquals("Crud Main|5 Crud Street|true", listOf("name", "address", "active").joinToString("|") { changed[it].asString() })
		assertEquals(listOf("Crud Annex"), names("/api/centers/options?search=crud", signIn("TEACHER").second))
		api.call("DELETE", "/api/centers/$id", token = admin).expect(200)
		api.call("GET", "/api/centers/$id", token = admin).expect(404, "CENTER_NOT_FOUND")
	}

	@Test
	fun `a center has a location`() {
		val id = create("Located Center")
		fun at(center: tools.jackson.databind.JsonNode) = center["lat"].asDouble() to center["lng"].asDouble()
		assertEquals(30.0444 to 31.2357, at(api.call("GET", "/api/centers/$id", token = admin).expect(200).body!!))
		assertEquals(-33.9 to 31.2357, at(api.call("PATCH", "/api/centers/$id", mapOf("lat" to -33.9), admin).expect(200).body!!))
		assertEquals(-33.9 to 31.2357, at(api.call("GET", "/api/centers/options?search=located", token = signIn("USER").second).expect(200).body!!["items"][0]))
		val errors = api.call("POST", "/api/centers", mapOf("name" to "x", "address" to "x", "lat" to 91), admin).expect(400, "VALIDATION_FAILED").body!!["errors"]
		assertEquals(setOf("lat", "lng"), errors.propertyNames().toSet())
		api.call("PATCH", "/api/centers/$id", mapOf("lng" to -180.5), admin).expect(400, "VALIDATION_FAILED")

		db.update("update centers set lat = null, lng = null where id = ?", "$id") // As before locations were added.
		api.call("PATCH", "/api/centers/$id", mapOf("lat" to 30), admin).expect(400, "INVALID_LOCATION")
		api.call("PATCH", "/api/centers/$id", mapOf("name" to "Still Located"), admin).expect(200)
	}

	private fun upload(center: Any, bytes: ByteArray, token: String = admin): Reply {
		// The name and type are wrong on purpose: only the content counts.
		val response = mvc.perform(
			multipart("/api/centers/$center/media").file(MockMultipartFile("file", "x.html", "text/html", bytes)).header("Authorization", "Bearer $token"),
		).andReturn().response
		return Reply(response.status, unwrap(response.status, json.readTree(response.getContentAsString(Charsets.UTF_8))))
	}
	private val image = ByteArrayOutputStream().also { ImageIO.write(BufferedImage(3200, 1600, BufferedImage.TYPE_INT_RGB), "png", it) }.toByteArray()
	private fun video(brand: String = "isom") = byteArrayOf(0, 0, 0, 24) + "ftyp$brand".toByteArray() + ByteArray(5000) { it.toByte() }

	@Test
	fun `a center has images and videos`() {
		val id = create("Media Center")
		val picture = upload(id, image).expect(201).body!!
		assertEquals("IMAGE image/jpeg", "${picture["kind"].asString()} ${picture["contentType"].asString()}")
		val clip = upload(id, video()).expect(201).body!!
		assertEquals("VIDEO video/mp4 5012", "${clip["kind"].asString()} ${clip["contentType"].asString()} ${clip["sizeBytes"].asInt()}")
		for (bad in listOf(video("qt  "), "<script>".toByteArray(), "%PDF-1.4".toByteArray(), ByteArray(0))) upload(id, bad).expect(400, "INVALID_MEDIA")
		upload(id, image.copyOf(10 * 1024 * 1024 + 1)).expect(413, "FILE_TOO_LARGE")
		upload(UNKNOWN, image).expect(404, "CENTER_NOT_FOUND")
		assertEquals(2, api.call("GET", "/api/centers/$id", token = admin).expect(200).body!!["media"].size())

		// Anyone signed in can look, but only admins change them.
		val user = signIn("USER").second
		fun path(media: tools.jackson.databind.JsonNode, center: UUID = id) = "/api/centers/$center/media/${media["id"].uuid()}"
		fun read(path: String, range: String? = null) = mvc.perform(
			get(path).header("Authorization", "Bearer $user").apply { range?.let { header("Range", it) } },
		).andReturn().response
		assertEquals(2, api.call("GET", "/api/centers/options?search=media center", token = user).body!!["items"][0]["media"].size())
		assertEquals(1600, ImageIO.read(read(path(picture)).contentAsByteArray.inputStream()).width)
		assertContentEquals(video(), read(path(clip)).contentAsByteArray)
		val part = read(path(clip), "bytes=4-7")
		assertEquals(206 to "ftyp", part.status to part.contentAsString)
		assertEquals(404, read(path(clip, create("Other Media"))).status)
		api.call("GET", path(clip)).expect(401)
		upload(id, image, user).expect(403)
		api.call("DELETE", path(clip), token = user).expect(403)

		fun files() = db.queryForList("select storage_key from center_media where center_id = ? order by id", String::class.java, "$id").map { Path.of("target/test-files", it!!) }
		val (pictureFile, clipFile) = files()
		api.call("DELETE", path(clip), token = admin).expect(200)
		assertTrue(Files.exists(pictureFile) && Files.notExists(clipFile))
		repeat(5) { upload(id, video()).expect(201) }
		upload(id, video()).expect(409, "TOO_MANY_MEDIA")
		// Refused while someone belongs to it, and then nothing is lost.
		val (teacherId) = signIn("TEACHER")
		api.call("PUT", "/api/centers/$id/teachers/$teacherId", token = admin).expect(200)
		api.call("DELETE", "/api/centers/$id", token = admin).expect(409, "CENTER_IN_USE")
		assertTrue(files().size == 6 && files().all(Files::exists))
		api.call("DELETE", "/api/centers/$id/teachers/$teacherId", token = admin).expect(200)
		val all = files()
		api.call("DELETE", "/api/centers/$id", token = admin).expect(200)
		// Hidden, but kept.
		assertTrue(all.isNotEmpty() && all == files() && all.all(Files::exists))
		assertEquals(404, read(path(picture)).status)
	}

	@Test
	fun `a teacher belongs to many centers`() {
		val (teacherId, teacher) = signIn("TEACHER")
		val places = "/api/me/teacher/places-and-prices"
		val (first, second, third) = listOf("Many A", "Many B", "Many C").map { create(it) }
		fun member(method: String, center: Any, user: Any = teacherId, token: String = admin) = api.call(method, "/api/centers/$center/teachers/$user", token = token)
		fun mine() = api.call("GET", places, token = teacher).expect(200).body!!["places"].values()
			.flatMap { it["centers"].values() }.map { it["name"].asString() }
		fun choose(vararg ids: UUID) = api.call("PUT", places, mapOf("places" to listOf(mapOf("place" to "CENTER", "centerIds" to ids.toList())), "prices" to emptyList<Any>()), teacher)

		member("PUT", second).expect(200)
		member("PUT", first).expect(200)
		member("PUT", first).expect(200)
		assertEquals(listOf("Many A", "Many B"), mine())
		assertEquals(1, api.call("GET", "/api/centers/$first", token = admin).body!!["teacherCount"].asInt())
		val listed = api.call("GET", "/api/centers/$first/teachers", token = admin).expect(200).body!!
		assertEquals(listOf(teacherId), listed["items"].values().map { it["id"].uuid() })
		api.call("DELETE", "/api/centers/$first", token = admin).expect(409, "CENTER_IN_USE")

		// The teacher chooses in the app. One that is switched off can be kept, but not newly chosen.
		for (id in listOf(first, third)) api.call("PUT", "/api/centers/$id/status", mapOf("active" to false), admin).expect(200)
		choose(first).expect(200)
		assertEquals(listOf("Many A"), mine())
		choose(first, third).expect(400, "INVALID_CENTER")
		choose(first, UNKNOWN).expect(400, "INVALID_CENTER")
		member("PUT", third).expect(400, "INVALID_CENTER")
		assertEquals(listOf("Many A"), mine())

		member("DELETE", first).expect(200)
		assertEquals(emptyList(), mine())
		choose(second).expect(200)
		// No longer teaching at centers means leaving them all.
		api.call("PUT", places, mapOf("places" to listOf(mapOf("place" to "TEACHER_HOME")), "prices" to emptyList<Any>()), teacher).expect(200)
		assertEquals(0, api.call("GET", "/api/centers/$second", token = admin).body!!["teacherCount"].asInt())

		member("PUT", UNKNOWN).expect(404, "CENTER_NOT_FOUND")
		member("PUT", second, UNKNOWN).expect(404, "USER_NOT_FOUND")
		member("PUT", second, signIn("USER").first).expect(409, "NOT_A_TEACHER")
	}

	@Test
	fun `only admins use the dashboard endpoints`() {
		val id = create("Private Center")
		val (teacherId, teacher) = signIn("TEACHER")
		val body = mapOf("name" to "x", "address" to "x") + place
		api.call("GET", "/api/centers", token = teacher).expect(403)
		api.call("POST", "/api/centers", body, teacher).expect(403)
		for ((method, path) in listOf("GET" to "$id", "PATCH" to "$id", "DELETE" to "$id", "GET" to "$id/teachers", "GET" to "$id/students",
			"PUT" to "$id/teachers/$teacherId", "DELETE" to "$id/teachers/$teacherId")) {
			api.call(method, "/api/centers/$path", body.takeIf { method == "PATCH" }, teacher).expect(403)
		}
		api.call("GET", "/api/centers/options").expect(401)
	}
}
