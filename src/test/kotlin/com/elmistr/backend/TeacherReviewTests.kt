package com.elmistr.backend

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import tools.jackson.databind.json.JsonMapper
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import java.util.UUID

/** Uses a real port as well, because MockMvc does not apply the upload limits. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FakeSenderConfig::class)
class TeacherReviewTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var sender: FakeSender
	@Autowired lateinit var db: JdbcTemplate
	@LocalServerPort var port = 0

	private val api by lazy { ApiClient(mvc, json) }
	private val pdf = "%PDF-1.7 test".toByteArray()

	@BeforeEach fun reset() = sender.clear()

	private fun signUp(role: String, vararg extra: Pair<String, Any>): Reply {
		val phone = Unique.phone()
		api.call("POST", "/api/auth/codes", mapOf("phone" to phone, "purpose" to "SIGN_UP")).expect(202)
		val form = mapOf(
			"firstName" to "Mariam", "lastName" to "Adel", "phone" to phone, "code" to sender.next().code,
			"password" to ApiClient.PASSWORD, "acceptTerms" to true,
		)
		return api.call("POST", "/api/auth/register/$role", form + extra).expect(201)
	}
	private fun teacher() = signUp("teacher", "subjects" to listOf("MATH"))

	/** The left half is red and the right half blue. */
	private fun image(format: String = "jpg", width: Int = 400, height: Int = 200): ByteArray {
		val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
		image.createGraphics().apply {
			color = Color.RED; fillRect(0, 0, width / 2, height)
			color = Color.BLUE; fillRect(width / 2, 0, width / 2, height)
			dispose()
		}
		return ByteArrayOutputStream().also { ImageIO.write(image, format, it) }.toByteArray()
	}

	/** Adds the EXIF block a phone writes: an orientation, then text standing in for the location. */
	private fun withExif(jpeg: ByteArray, orientation: Int): ByteArray {
		val tiff = byteArrayOf(0x4D, 0x4D, 0, 42, 0, 0, 0, 8, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, orientation.toByte(), 0, 0, 0, 0, 0, 0)
		val body = "Exif".toByteArray() + byteArrayOf(0, 0) + tiff + "SECRET-PLACE".toByteArray()
		return jpeg.copyOf(2) + byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 0, (body.size + 2).toByte()) + body + jpeg.drop(2)
	}

	private fun upload(token: String, kind: String, bytes: ByteArray): Reply {
		// The name and type are wrong on purpose: only the content counts.
		val response = mvc.perform(
			multipart(FILES).file(MockMultipartFile("file", "../../x.html", "text/html", bytes)).param("kind", kind)
				.header("Authorization", "Bearer $token"),
		).andReturn().response
		return Reply(response.status, unwrap(response.status, json.readTree(response.getContentAsString(Charsets.UTF_8))))
	}
	private fun download(token: String, path: String): MockHttpServletResponse =
		mvc.perform(get(path).header("Authorization", "Bearer $token")).andReturn().response
	private fun review(token: String, places: List<String> = listOf("CENTER", "STUDENT_HOME")) =
		api.call("POST", "/api/me/teacher/review", mapOf("places" to places), token)
	private fun approve(id: UUID) = api.call("PUT", "/api/users/$id/status", mapOf("status" to "ACTIVE"), api.root()).expect(200)
	private fun id(reply: Reply) = reply.expect(201).body!!["id"].uuid()
	private fun storedFile(id: UUID): Path =
		Path.of("target/test-files", db.queryForObject("select storage_key from teacher_files where id = ?", String::class.java, "$id")!!)

	@Test
	fun `sends the photo and ID for review and an admin checks them`() {
		val teacher = teacher()
		val token = teacher.access
		review(token).expect(400, "PHOTO_AND_ID_REQUIRED")
		id(upload(token, "PHOTO", image()))
		id(upload(token, "ID_FRONT", image("png")))
		review(token).expect(400, "PHOTO_AND_ID_REQUIRED")
		val back = image()
		val backId = id(upload(token, "ID_BACK", back))
		review(token, emptyList()).expect(400, "VALIDATION_FAILED")
		val sent = review(token).expect(200).body!!
		assertEquals("PENDING_APPROVAL", sent["status"].asString())
		assertEquals(listOf("CENTER", "STUDENT_HOME"), sent["teachingPlaces"].values().map { it.asString() })
		assertFalse(sent["reviewRequestedAt"].isNull)

		val path = "/api/users/${teacher.userId}/files"
		val root = api.root()
		fun waiting() = api.call("GET", "/api/users?awaitingReview=true&sort=reviewRequestedAt&size=100", token = root).expect(200)
			.body!!["items"].values().map { it["id"].uuid() }
		assertTrue(teacher.userId in waiting())
		assertFalse(teacher().userId in waiting(), "has not sent anything yet")
		assertEquals(3, api.call("GET", path, token = root).expect(200).body!!.size())
		val file = download(root, "$path/$backId")
		assertEquals("image/jpeg", file.contentType)
		assertEquals("nosniff", file.getHeader("X-Content-Type-Options"))
		assertTrue(file.getHeader("Cache-Control").orEmpty().contains("no-store"))
		assertContentEquals(back, file.contentAsByteArray)
		api.call("GET", "/api/users/$UNKNOWN/files", token = root).expect(404, "USER_NOT_FOUND")

		approve(teacher.userId)
		assertFalse(teacher.userId in waiting())
		upload(token, "ID_FRONT", image()).expect(409, "ALREADY_APPROVED")
		review(token).expect(409, "ALREADY_APPROVED")
		upload(token, "PHOTO", image()).expect(201)
	}

	@Test
	fun `an admin turns down a teacher who fixes it and is approved`() {
		val teacher = teacher()
		val token = teacher.access
		val root = api.root()
		fun reject(reason: String = " The ID photo is blurry ", by: String = root) =
			api.call("POST", "/api/users/${teacher.userId}/reject", mapOf("reason" to reason), by)
		fun me() = api.call("GET", "/api/me", token = token).expect(200).body!!

		listOf("PHOTO", "ID_FRONT", "ID_BACK").forEach { upload(token, it, image()).expect(201) }
		reject().expect(409, "NOT_UNDER_REVIEW")
		review(token).expect(200)
		reject(by = token).expect(403)
		reject(reason = " ").expect(400, "VALIDATION_FAILED")
		reject(reason = "x".repeat(501)).expect(400, "VALIDATION_FAILED")
		reject().expect(200)
		reject().expect(409, "NOT_UNDER_REVIEW")
		assertEquals("PENDING_APPROVAL", me()["status"].asString())
		assertEquals("The ID photo is blurry", me()["rejectionReason"].asString())
		assertTrue(me()["reviewRequestedAt"].isNull)

		// The reason stays while the teacher fixes it, until they send it again.
		upload(token, "ID_FRONT", image()).expect(201)
		assertEquals("The ID photo is blurry", me()["rejectionReason"].asString())
		assertTrue(review(token).expect(200).body!!["rejectionReason"].isNull)

		// An admin can also change their mind and approve.
		reject().expect(200)
		approve(teacher.userId)
		assertTrue(me()["rejectionReason"].isNull)
		reject().expect(409, "NOT_UNDER_REVIEW")
		api.call("POST", "/api/users/$UNKNOWN/reject", mapOf("reason" to "x"), root).expect(404, "USER_NOT_FOUND")
	}

	private fun price(grade: String, place: String, one: Any = 180) =
		mapOf("grade" to grade, "place" to place, "oneSession" to one, "severalSessions" to 170, "term" to 150, "fullYear" to 135)
	private val centerId by lazy {
		id(api.call("POST", "/api/centers", mapOf("name" to " El Nour Center ", "address" to "Nasr City", "lat" to 30.05, "lng" to 31.33), api.root()))
	}
	private val center by lazy { mapOf("place" to "CENTER", "centerIds" to listOf(centerId), "address" to "ignored", "maxDistanceKm" to 9) }
	private val students = mapOf("place" to "STUDENT_HOME", "maxDistanceKm" to 5, "lat" to 30.1, "lng" to 31.2, "centerIds" to listOf(UNKNOWN), "address" to "ignored")
	private fun save(token: String, places: List<Any>, prices: List<Any>) =
		api.call("PUT", PRICES, mapOf("places" to places, "prices" to prices), token)

	@Test
	fun `a teacher under review sets places and prices`() {
		val token = teacher().access
		val empty = api.call("GET", PRICES, token = token).expect(200).body!!
		profile(token, "grades" to listOf("PREP_3", "PREP_1")).expect(200)
		assertTrue(empty["places"].isEmpty && empty["prices"].isEmpty)

		save(token, listOf(students, center), listOf(price("PREP_3", "STUDENT_HOME", 260), price("PREP_3", "CENTER"), price("PREP_1", "CENTER"))).expect(200)
		val saved = api.call("GET", PRICES, token = token).expect(200).body!!
		assertEquals(
			"""[{"place":"CENTER","centers":[{"id":"$centerId","name":"El Nour Center","address":"Nasr City","lat":30.05,"lng":31.33,"active":true,"media":[]}],"address":null,"maxDistanceKm":null,"lat":null,"lng":null},""" +
				"""{"place":"STUDENT_HOME","centers":[],"address":null,"maxDistanceKm":5,"lat":30.1,"lng":31.2}]""", saved["places"].toString(),
		)
		assertEquals(listOf("PREP_1 CENTER 180", "PREP_3 CENTER 180", "PREP_3 STUDENT_HOME 260"),
			saved["prices"].values().map { "${it["grade"].asString()} ${it["place"].asString()} ${it["oneSession"].asInt()}" })

		// Saving again changes, adds and removes rows.
		val home = mapOf("place" to "TEACHER_HOME", "address" to "12 Test Street")
		val changed = save(token, listOf(center, home), listOf(price("PREP_3", "CENTER", 200), price("PREP_3", "TEACHER_HOME"))).expect(200).body!!
		assertEquals(changed, api.call("GET", PRICES, token = token).body)
		assertEquals(listOf(200, 180), changed["prices"].values().map { it["oneSession"].asInt() })
		assertEquals("12 Test Street", changed["places"][1]["address"].asString())
		val other = mapOf("place" to "OTHER", "address" to " Online ", "maxDistanceKm" to 3)
		val online = save(token, listOf(center, home, other), listOf(price("PREP_3", "CENTER"), price("PREP_3", "TEACHER_HOME"), price("PREP_3", "OTHER", 90))).expect(200).body!!
		assertEquals("Online true", "${online["places"][2]["address"].asString()} ${online["places"][2]["maxDistanceKm"].isNull}")
		assertEquals(90, online["prices"].values().last()["oneSession"].asInt())
		save(token, listOf(other + ("address" to " ")), emptyList()).expect(400, "PLACE_NOT_DESCRIBED")
		save(token, listOf(center, home), listOf(price("PREP_3", "CENTER"))).expect(200)
		// The account response lists the kinds of place, never the home address.
		assertEquals("""["CENTER","TEACHER_HOME"]""", api.call("GET", "/api/me", token = token).body!!["teachingPlaces"].toString())
		assertTrue(api.call("GET", PRICES, token = teacher().access).body!!["prices"].isEmpty)
	}

	@Test
	fun `sending for review keeps the details and prices of the same places`() {
		val token = teacher().access
		profile(token, "grades" to listOf("SEC_1")).expect(200)
		save(token, listOf(center, students), listOf(price("SEC_1", "CENTER"), price("SEC_1", "STUDENT_HOME"))).expect(200)
		listOf("PHOTO", "ID_FRONT", "ID_BACK").forEach { upload(token, it, image()).expect(201) }
		review(token, listOf("CENTER", "TEACHER_HOME")).expect(200)
		val after = api.call("GET", PRICES, token = token).body!!
		assertEquals(listOf("CENTER", "TEACHER_HOME"), after["places"].values().map { it["place"].asString() })
		assertEquals("El Nour Center", after["places"][0]["centers"][0]["name"].asString())
		assertEquals(listOf("CENTER"), after["prices"].values().map { it["place"].asString() })
	}

	@Test
	fun `refuses places and prices that do not make sense`() {
		val token = teacher().access
		save(token, listOf(center), listOf(price("PREP_3", "CENTER"))).expect(400, "PRICE_WITHOUT_GRADE")
		profile(token, "grades" to listOf("PREP_3")).expect(200)
		save(token, listOf(center), listOf(price("PREP_3", "CENTER"))).expect(200)
		save(token, emptyList(), emptyList()).expect(400, "VALIDATION_FAILED")
		save(token, listOf(center, center), emptyList()).expect(400, "DUPLICATE_PLACE")
		save(token, listOf(center), listOf(price("PREP_3", "CENTER"), price("PREP_3", "CENTER", 190))).expect(400, "DUPLICATE_PRICE")
		save(token, listOf(center), listOf(price("PREP_3", "TEACHER_HOME"))).expect(400, "PRICE_WITHOUT_PLACE")
		save(token, listOf(students + ("maxDistanceKm" to 0)), emptyList()).expect(400, "VALIDATION_FAILED")
		for (bad in listOf(0, -5, 100_001, 150.5)) {
			val errors = save(token, listOf(center), listOf(price("PREP_3", "CENTER", bad))).expect(400, "VALIDATION_FAILED").body!!["errors"]
			assertTrue(errors.toString().contains("oneSession"), "$bad: $errors")
		}
		save(token, listOf(center), listOf(price("PREP_3", "CENTER") - "term")).expect(400, "VALIDATION_FAILED")
		assertEquals(180, api.call("GET", PRICES, token = token).body!!["prices"][0]["oneSession"].asInt(), "a refused save changed something")
		val parent = signUp("user").access
		api.call("GET", PRICES, token = parent).expect(403)
		save(parent, listOf(center), emptyList()).expect(403)
	}

	private fun profile(token: String, vararg fields: Pair<String, Any?>) = api.call("PATCH", PROFILE, mapOf(*fields), token)

	@Test
	fun `teacher fills in the profile`() {
		val token = teacher().access
		assertEquals(
			"""{"about":null,"yearsOfExperience":null,"takingNewStudents":true,"grades":[],"subjects":["MATH"]}""",
			api.call("GET", PROFILE, token = token).expect(200).body.toString(),
		)
		profile(token, "about" to " I explain in Arabic. ", "yearsOfExperience" to 11, "grades" to listOf("PREP_3", "PREP_1")).expect(200)
		val after = profile(token, "takingNewStudents" to false).expect(200).body
		assertEquals(
			"""{"about":"I explain in Arabic.","yearsOfExperience":11,"takingNewStudents":false,"grades":["PREP_1","PREP_3"],"subjects":["MATH"]}""",
			after.toString(),
		)
		assertEquals(after, api.call("GET", PROFILE, token = token).body)
		val me = "/api/users/${api.call("GET", "/api/me", token = token).userId}"
		assertEquals(after, api.call("GET", "$me/teacher-profile", token = api.root()).expect(200).body)
		api.call("GET", "$me/places-and-prices", token = api.root()).expect(200)
		for (page in listOf("teacher-profile", "places-and-prices")) api.call("GET", "$me/$page", token = token).expect(403)
		assertTrue(profile(token, "about" to "").expect(200).body!!["about"].isNull)
		for (bad in listOf("about" to "x".repeat(1001), "yearsOfExperience" to -1, "grades" to emptyList<String>())) {
			profile(token, bad).expect(400, "VALIDATION_FAILED")
		}
		profile(token, "grades" to listOf("PREP_9")).expect(400, "INVALID_GRADE")
		profile(token, "grades" to listOf("prep_1")).expect(400, "INVALID_GRADE")
		val parent = signUp("user").access
		profile(parent, "about" to "x").expect(403)
		api.call("GET", PROFILE, token = parent).expect(403)
	}

	@Test
	fun `removing a grade removes its prices`() {
		val token = teacher().access
		profile(token, "grades" to listOf("PREP_1", "PREP_3")).expect(200)
		save(token, listOf(center), listOf(price("PREP_1", "CENTER"), price("PREP_3", "CENTER"))).expect(200)
		profile(token, "about" to "x").expect(200)
		assertEquals(2, api.call("GET", PRICES, token = token).body!!["prices"].size())
		profile(token, "grades" to listOf("SEC_1", "PREP_3", "PRIMARY_4")).expect(200).also {
			// In school order, not alphabetical.
			assertEquals("""["PRIMARY_4","PREP_3","SEC_1"]""", it.body!!["grades"].toString())
		}
		assertEquals(listOf("PREP_3"), api.call("GET", PRICES, token = token).body!!["prices"].values().map { it["grade"].asString() })
	}

	@Test
	fun `an admin changes the subjects and grades of a teacher`() {
		val teacher = teacher()
		val token = teacher.access
		profile(token, "grades" to listOf("PREP_1", "PREP_3")).expect(200)
		save(token, listOf(center), listOf(price("PREP_1", "CENTER"), price("PREP_3", "CENTER"))).expect(200)
		fun teach(subjects: List<String>, grades: List<String>, id: Any = teacher.userId, by: String = api.root()) =
			api.call("PUT", "/api/users/$id/teaching", mapOf("subjects" to subjects, "grades" to grades), by)

		val saved = teach(listOf("PHYSICS", "MATH", "CHEMISTRY"), listOf("SEC_1", "PREP_3")).expect(200).body!!
		assertEquals("""["CHEMISTRY","MATH","PHYSICS"]""", saved["subjects"].toString())
		assertEquals("""["PREP_3","SEC_1"]""", saved["grades"].toString())
		assertEquals(saved, api.call("GET", PROFILE, token = token).body)
		assertEquals(listOf("PREP_3"), api.call("GET", PRICES, token = token).body!!["prices"].values().map { it["grade"].asString() })

		teach(emptyList(), listOf("PREP_3")).expect(400, "VALIDATION_FAILED")
		teach(listOf("KLINGON"), listOf("PREP_3")).expect(400, "INVALID_SUBJECT")
		// The subject is fine, but nothing is saved when the grade is wrong.
		teach(listOf("FRENCH"), listOf("PREP_9")).expect(400, "INVALID_GRADE")
		assertEquals(saved, api.call("GET", PROFILE, token = token).body)
		teach(listOf("MATH"), emptyList(), by = token).expect(403)
		teach(listOf("MATH"), emptyList(), id = signUp("user").userId).expect(409, "NOT_A_TEACHER")
		teach(listOf("MATH"), emptyList(), id = UNKNOWN).expect(404, "USER_NOT_FOUND")
	}

	@Test
	fun `certificates added after approval wait for a check`() {
		val teacher = teacher()
		val token = teacher.access
		val root = api.root()
		fun unchecked() = api.call("GET", FILES, token = token).body!!.values().filter { it["checkedAt"].isNull }.map { it["id"].uuid() }
		listOf("PHOTO", "ID_FRONT", "ID_BACK").forEach { upload(token, it, image()).expect(201) }
		assertEquals(3, unchecked().size)
		approve(teacher.userId)
		assertTrue(unchecked().isEmpty())

		val certificate = id(upload(token, "CERTIFICATE", pdf))
		assertEquals(listOf(certificate), unchecked())
		// Coming back from a suspension is not a check.
		api.call("PUT", "/api/users/${teacher.userId}/status", mapOf("status" to "SUSPENDED"), root).expect(200)
		approve(teacher.userId)
		assertEquals(listOf(certificate), unchecked())

		val check = "/api/users/${teacher.userId}/files/$certificate/check"
		api.call("POST", check, token = token).expect(403)
		assertFalse(api.call("POST", check, token = root).expect(200).body!!["checkedAt"].isNull)
		assertTrue(unchecked().isEmpty())
		api.call("POST", "/api/users/$UNKNOWN/files/$certificate/check", token = root).expect(404, "FILE_NOT_FOUND")
		api.call("DELETE", "$FILES/$certificate", token = token).expect(200)
	}

	@Test
	fun `a teacher created by an admin can add an ID until it is checked`() {
		val email = Unique.email()
		val userId = api.createUser("TEACHER", email).expect(201).userId
		val token = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
		upload(token, "ID_FRONT", image()).expect(201)
		val front = id(upload(token, "ID_FRONT", image()))
		api.call("POST", "/api/users/$userId/files/$front/check", token = api.root()).expect(200)
		upload(token, "ID_FRONT", image()).expect(409, "ALREADY_APPROVED")
	}

	@Test
	fun `only the teacher and admins can open the files`() {
		val teacher = teacher()
		val file = id(upload(teacher.access, "ID_FRONT", image()))
		val other = teacher().access
		assertEquals(200, download(teacher.access, "$FILES/$file").status)
		assertEquals(404, download(other, "$FILES/$file").status)
		assertEquals(403, download(other, "/api/users/${teacher.userId}/files/$file").status)
		assertEquals(404, download(api.root(), "/api/users/$UNKNOWN/files/$file").status)
		val parent = signUp("user").access
		assertEquals(403, download(parent, FILES).status)
		upload(parent, "PHOTO", image()).expect(403)
		assertEquals(401, mvc.perform(get("$FILES/$file")).andReturn().response.status)
	}

	@Test
	fun `replacing or removing a file deletes the old one`() {
		val token = teacher().access
		listOf("PHOTO", "ID_FRONT", "ID_BACK").forEach { upload(token, it, image()).expect(201) }
		review(token).expect(200)
		val files = api.call("GET", FILES, token = token).body!!.values()
		val front = files.single { it["kind"].asString() == "ID_FRONT" }["id"].uuid()
		val old = storedFile(front)
		assertTrue(Files.exists(old))
		upload(token, "PHOTO", image()).expect(201)
		assertFalse(api.call("GET", "/api/me", token = token).body!!["reviewRequestedAt"].isNull)
		upload(token, "ID_FRONT", image()).expect(201)
		assertFalse(Files.exists(old))
		assertTrue(api.call("GET", "/api/me", token = token).body!!["reviewRequestedAt"].isNull, "a new ID needs a new review")
		assertEquals(3, api.call("GET", FILES, token = token).body!!.size())

		val certificates = List(5) { id(upload(token, "CERTIFICATE", pdf)) }
		val before = Files.list(Path.of("target/test-files")).use { it.count() }
		upload(token, "CERTIFICATE", pdf).expect(409, "TOO_MANY_CERTIFICATES")
		assertEquals(before, Files.list(Path.of("target/test-files")).use { it.count() }, "a refused file was left on disk")
		val removed = storedFile(certificates[0])
		api.call("DELETE", "$FILES/${certificates[0]}", token = token).expect(200)
		assertFalse(Files.exists(removed))
		val photo = api.call("GET", FILES, token = token).body!!.values().single { it["kind"].asString() == "PHOTO" }["id"].uuid()
		api.call("DELETE", "$FILES/$photo", token = token).expect(404, "FILE_NOT_FOUND")
	}

	@Test
	fun `accepts only real images, and PDF for certificates`() {
		val token = teacher().access
		for (bytes in listOf(ByteArray(0), "<html>".toByteArray(), pdf, image().copyOf(20))) {
			upload(token, "PHOTO", bytes).expect(400, "INVALID_FILE")
		}
		upload(token, "ID_BACK", pdf).expect(400, "INVALID_FILE")
		assertEquals("application/pdf", upload(token, "CERTIFICATE", pdf).expect(201).body!!["contentType"].asString())
		upload(token, "PASSPORT", image()).expect(400, "INVALID_PARAMETER")
	}

	@Test
	fun `profile photo is turned upright, made smaller and loses its location`() {
		val token = teacher().access
		// 6 means "turn a quarter clockwise": the red left half ends up on top.
		for ((orientation, redOnTop) in listOf(6 to true, 8 to false)) {
			val file = id(upload(token, "PHOTO", withExif(image(width = 3000, height = 1500), orientation)))
			val bytes = download(token, "$FILES/$file").contentAsByteArray
			assertFalse(String(bytes, Charsets.ISO_8859_1).contains("SECRET-PLACE"))
			val photo = ImageIO.read(bytes.inputStream())
			assertEquals(512 to 1024, photo.width to photo.height)
			assertEquals(redOnTop, Color(photo.getRGB(256, 100)).red > 200)
			assertEquals(redOnTop, Color(photo.getRGB(256, 900)).blue > 200)
		}
	}

	@Test
	fun `a file over the limit gets a clear error`() {
		val token = teacher().access
		fun send(size: Int): HttpResponse<String> {
			val head = "--b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.jpg\"\r\n\r\n".toByteArray()
			val request = HttpRequest.newBuilder(URI("http://localhost:$port$FILES?kind=ID_FRONT"))
				.header("Authorization", "Bearer $token").header("Content-Type", "multipart/form-data; boundary=b")
				.POST(HttpRequest.BodyPublishers.ofByteArray(head + image().copyOf(size) + "\r\n--b--\r\n".toByteArray())).build()
			return HttpClient.newHttpClient().use { it.send(request, HttpResponse.BodyHandlers.ofString()) }
		}
		assertEquals(201, send(10 * 1024 * 1024).statusCode())
		for (size in listOf(10 * 1024 * 1024 + 1, 60 * 1024 * 1024)) {
			val refused = send(size)
			assertEquals(413, refused.statusCode())
			assertEquals("FILE_TOO_LARGE", json.readTree(refused.body())["code"].asString())
		}
	}

	private companion object {
		const val FILES = "/api/me/teacher/files"
		const val PROFILE = "/api/me/teacher/profile"
		const val PRICES = "/api/me/teacher/places-and-prices"
	}
}
