package com.elmistr.backend

import com.elmistr.backend.entities.Season
import com.elmistr.backend.services.Location
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.UUID
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** All tests share one database, so each looks around its own [spot], far from the others. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(FakeSenderConfig::class)
@ActiveProfiles("test")
class TeacherSearchTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	private val api by lazy { ApiClient(mvc, json) }
	private val root by lazy { api.root() }
	private val today = Season.today()

	private fun signIn(email: String): String =
		api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access

	private inner class Parent(val spot: Location) {
		val email = Unique.email()
		val id = api.createUser("USER", email, token = root).expect(201).userId
		val token = signIn(email)
		val child = child("PREP_3")

		fun child(grade: String) = api.call(
			"POST", "/api/me/children", mapOf("firstName" to "Omar $grade", "lastName" to "Hassan", "grade" to grade, "schoolType" to "ARABIC"), token,
		).expect(201).body!!["id"].uuid()
		fun search(more: String = "", child: UUID? = this.child) =
			api.call("GET", "/api/teachers?lat=${spot.lat}&lng=${spot.lng}" + (child?.let { "&childId=$it" } ?: "") + more, token = token)
		fun find(more: String = "", child: UUID? = this.child): List<JsonNode> = search(more, child).expect(200).body!!["items"].values().toList()
		fun ids(more: String = "", child: UUID? = this.child) = find(more, child).map { it["id"].uuid() }
		fun open(teacher: Teacher, more: String = "") = api.call("GET", "/api/teachers/${teacher.id}?childId=$child$more", token = token)
	}

	private inner class Teacher(val at: Location) {
		val email = Unique.email()
		val id = api.createUser("TEACHER", email, token = root).expect(201).userId
		val token = signIn(email)

		init {
			api.call("PUT", "/api/me/subjects", mapOf("subjects" to listOf("MATH")), token).expect(200)
			api.call("PATCH", "/api/me/teacher/profile", mapOf("grades" to listOf("PREP_2", "PREP_3")), token).expect(200)
		}

		fun call(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/teacher/$path", body, token)
		fun price(place: String, one: Int, grade: String = "PREP_3") =
			mapOf("grade" to grade, "place" to place, "oneSession" to one, "severalSessions" to 120, "term" to 100, "fullYear" to 90)
		fun save(places: List<Map<String, Any?>>, prices: List<Map<String, Any>>) = call("PUT", "places-and-prices", mapOf("places" to places, "prices" to prices))
		fun home(price: Int = 150, grade: String = "PREP_3") = apply {
			save(listOf(mapOf("place" to "TEACHER_HOME", "address" to "8 Hidden Road", "lat" to at.lat, "lng" to at.lng)), listOf(price("TEACHER_HOME", price, grade))).expect(200)
		}
		fun season() = call("POST", "seasons", mapOf("startDate" to "$today", "endDate" to "${today.plusDays(100)}")).expect(201).body!!["id"].uuid()
	}

	/** Moves by about that many km to the north. */
	private fun Location.north(km: Double) = Location(lat + km / 111.2, lng)
	private fun slot(day: String, time: String) = mapOf("day" to day, "startTime" to time, "minutes" to 60)

	@Test
	fun `finds the nearest teachers first`() {
		val parent = Parent(Location(20.0, 20.0))
		val far = Teacher(parent.spot.north(2.4)).home()
		val near = Teacher(parent.spot.north(0.9)).home()
		val outside = Teacher(parent.spot.north(4.5)).home()
		assertEquals(listOf(near.id, far.id), parent.ids())
		assertEquals(listOf(near.id, far.id, outside.id), parent.ids("&distanceKm=10"))
		assertEquals(emptyList(), Parent(Location(21.0, 20.0)).ids())

		val second = parent.search("&page=1&size=1").expect(200).body!!
		assertEquals(listOf(far.id), second["items"].values().map { it["id"].uuid() })
		assertEquals(listOf(2, 2), listOf(second["totalItems"].asInt(), second["totalPages"].asInt()))
		assertEquals(0, parent.search("&page=2147483647&size=100").expect(200).body!!["items"].size())
	}

	@Test
	fun `leaves out who cannot be booked`() {
		val parent = Parent(Location(20.0, 22.0))
		val teacher = Teacher(parent.spot).home()
		Teacher(parent.spot).home(grade = "PREP_2")
		Teacher(parent.spot).save(listOf(mapOf("place" to "TEACHER_HOME")), listOf(teacher.price("TEACHER_HOME", 150))).expect(200)
		assertEquals(listOf(teacher.id), parent.ids())

		teacher.call("PATCH", "profile", mapOf("takingNewStudents" to false)).expect(200)
		assertEquals(emptyList(), parent.ids())
		assertFalse(parent.open(teacher).expect(200).body!!["takingNewStudents"].asBoolean())
		teacher.call("PATCH", "profile", mapOf("takingNewStudents" to true)).expect(200)

		api.call("PUT", "/api/users/${teacher.id}/status", mapOf("status" to "SUSPENDED"), root).expect(200)
		assertEquals(emptyList(), parent.ids())
		parent.open(teacher).expect(404, "USER_NOT_FOUND")
	}

	@Test
	fun `filters by subject, price, place and day`() {
		val parent = Parent(Location(20.0, 24.0))
		val teacher = Teacher(parent.spot).home(price = 200)
		val list = listOf(teacher.id)
		assertEquals(list, parent.ids("&subject=MATH"))
		assertEquals(emptyList(), parent.ids("&subject=ARABIC"))
		assertEquals(list, parent.ids("&maxPrice=200"))
		assertEquals(emptyList(), parent.ids("&maxPrice=199"))
		assertEquals(list, parent.ids("&place=TEACHER_HOME"))
		assertEquals(emptyList(), parent.ids("&place=STUDENT_HOME"))
		assertEquals(emptyList(), parent.ids("&place=CENTER"))

		assertEquals(emptyList(), parent.ids("&days=MONDAY"))
		val season = teacher.season()
		api.addSlots(season, listOf(slot("SATURDAY", "10:00"), slot("MONDAY", "10:00")), teacher.token).expect(201)
		assertEquals(listOf("SATURDAY", "MONDAY"), parent.find().single()["freeDays"].values().map { it.asString() })
		assertEquals(list, parent.ids("&days=MONDAY&days=TUESDAY"))
		assertEquals(emptyList(), parent.ids("&days=TUESDAY"))
	}

	@Test
	fun `a full group is not free, and one for another grade neither`() {
		val parent = Parent(Location(20.0, 26.0))
		val teacher = Teacher(parent.spot)
		teacher.save(
			listOf(mapOf("place" to "TEACHER_HOME", "lat" to parent.spot.lat, "lng" to parent.spot.lng)),
			listOf(teacher.price("TEACHER_HOME", 150), teacher.price("TEACHER_HOME", 150, "PREP_2")),
		).expect(200)
		val season = teacher.season()
		fun group(grade: String, day: String): UUID = teacher.call(
			"POST", "seasons/$season/groups",
			mapOf("name" to "$grade $day", "grade" to grade, "place" to "TEACHER_HOME", "seats" to 1, "slotIds" to api.slotIds(season, listOf(slot(day, "17:00")), teacher.token)),
		).expect(201).body!!["id"].uuid()
		val group = group("PREP_3", "SUNDAY")
		group("PREP_2", "FRIDAY")
		fun free() = parent.find().single()["freeDays"].values().map { it.asString() }
		fun times() = parent.open(teacher).expect(200).body!!["times"].values().map { it["day"].asString() to it["free"].asBoolean() }
		assertEquals(listOf("SUNDAY"), free())
		assertEquals(listOf("SUNDAY" to true, "FRIDAY" to false), times())
		assertEquals(1, parent.open(teacher).body!!["places"][0]["groupSeats"].asInt())

		val other = Parent(parent.spot)
		val booking = api.call("POST", "/api/me/bookings", mapOf("teacherId" to teacher.id, "childId" to other.child, "groupId" to group, "length" to "TERM"), other.token)
			.expect(201).body!!["booking"]["id"].uuid()
		teacher.call("POST", "bookings/$booking/accept", emptyMap<String, Any>()).expect(200)
		assertEquals(emptyList(), free())
		assertEquals(listOf("SUNDAY" to false, "FRIDAY" to false), times())
		assertEquals(emptyList(), parent.ids("&days=SUNDAY"))
	}

	@Test
	fun `never tells where a teacher lives`() {
		val parent = Parent(Location(20.0, 28.0))
		val home = Location(20.00123, 28.00456)
		val teacher = Teacher(home).home()
		val neighbour = Teacher(Location(20.0041, 28.0009)).home()
		val found = parent.find()
		for (place in found.map { it["places"][0] } + listOf(parent.open(teacher, "&lat=20&lng=28").expect(200).body!!["places"][0])) {
			// The same for everyone in this square.
			assertEquals(20.0025 to 28.0025, place["lat"].asDouble() to place["lng"].asDouble())
			assertEquals(0.4, place["distanceKm"].asDouble())
			assertTrue(place["approximate"].asBoolean())
		}
		assertEquals(setOf(teacher.id, neighbour.id), found.map { it["id"].uuid() }.toSet())
		val profile = parent.open(teacher).expect(200).body!!
		assertTrue(profile["places"][0]["address"].isNull && profile["places"][0]["distanceKm"].isNull)
		assertFalse("Hidden" in "$profile" || "00123" in "$profile" || "Hidden" in "$found" || "00123" in "$found")
		// The teacher gets back what they saved.
		val own = teacher.call("GET", "places-and-prices").expect(200).body!!["places"][0]
		assertEquals(home, Location(own["lat"].asDouble(), own["lng"].asDouble()))
	}

	@Test
	fun `a teacher comes only as far as they travel`() {
		val parent = Parent(Location(20.0, 30.0))
		val teacher = Teacher(parent.spot.north(4.0))
		fun travels(km: Int?) = teacher.save(
			listOf(mapOf("place" to "STUDENT_HOME", "maxDistanceKm" to km, "lat" to teacher.at.lat, "lng" to teacher.at.lng)), listOf(teacher.price("STUDENT_HOME", 250)),
		).expect(200)
		travels(3)
		assertEquals(emptyList(), parent.ids("&distanceKm=10"))
		travels(5)
		assertEquals(listOf(teacher.id), parent.ids("&distanceKm=10"))
		assertEquals(emptyList(), parent.ids("&distanceKm=2"))
		travels(null)
		assertEquals(listOf(teacher.id), parent.ids("&distanceKm=10"))
	}

	@Test
	fun `centers are shown exactly, and other places only when asked for`() {
		val parent = Parent(Location(20.0, 32.0))
		fun center(name: String, at: Location) = api.call("POST", "/api/centers", mapOf("name" to name, "address" to "$name Street", "lat" to at.lat, "lng" to at.lng), root).expect(201).body!!["id"].uuid()
		val near = center("Near", parent.spot.north(1.0))
		val far = center("Far", parent.spot.north(2.0))
		val outside = center("Outside", parent.spot.north(50.0))
		val teacher = Teacher(parent.spot)
		teacher.save(
			listOf(mapOf("place" to "CENTER", "centerIds" to listOf(near, far, outside)), mapOf("place" to "OTHER", "address" to "Online")),
			listOf(teacher.price("CENTER", 180), teacher.price("OTHER", 100)),
		).expect(200)
		val places = parent.find().single()["places"].values().toList()
		assertEquals(listOf("Near" to 1.0, "Far" to 2.0), places.map { it["center"]["name"].asString() to it["distanceKm"].asDouble() })
		assertTrue(abs(places[0]["lat"].asDouble() - parent.spot.north(1.0).lat) < 1e-9 && !places[0]["approximate"].asBoolean())

		api.call("PUT", "/api/centers/$near/status", mapOf("active" to false), root).expect(200)
		assertEquals(listOf("Far"), parent.find().single()["places"].values().map { it["center"]["name"].asString() })

		val online = parent.find("&place=OTHER&size=100").single { it["id"].uuid() == teacher.id }["places"].values().single()
		assertTrue(online["distanceKm"].isNull && online["price"].asInt() == 100)
		val profile = parent.open(teacher, "&lat=20&lng=32").expect(200).body!!["places"].values().map { it["address"].asString() }
		assertEquals(listOf("Far Street", "Outside Street", "Online"), profile)
	}

	@Test
	fun `a user who studies finds teachers too`() {
		val parent = Parent(Location(20.0, 34.0))
		val teacher = Teacher(parent.spot)
		teacher.save(
			listOf(mapOf("place" to "TEACHER_HOME", "lat" to parent.spot.lat, "lng" to parent.spot.lng)),
			listOf(teacher.price("TEACHER_HOME", 150), teacher.price("TEACHER_HOME", 90, "PREP_2")),
		).expect(200)
		// The grade is not known yet, so the lowest price counts.
		assertEquals(90, parent.find(child = null).single()["places"].values().single()["price"].asInt())
		api.call("PATCH", "/api/me", mapOf("grade" to "PREP_3"), parent.token).expect(200)
		assertEquals(150, parent.find(child = null).single()["places"].values().single()["price"].asInt())
		assertEquals(emptyList(), parent.ids(child = parent.child("SEC_1")))
	}

	@Test
	fun `shows only a photo that was checked`() {
		val parent = Parent(Location(20.0, 36.0))
		val teacher = Teacher(parent.spot).home()
		val image = ByteArrayOutputStream().also { ImageIO.write(BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB), "jpg", it) }.toByteArray()
		fun upload(kind: String) = mvc.perform(
			multipart("/api/me/teacher/files").file(MockMultipartFile("file", image)).param("kind", kind).header("Authorization", "Bearer ${teacher.token}"),
		).andReturn().response.let { json.readTree(it.contentAsString)["data"]["id"].uuid() }
		fun check(id: UUID) = api.call("POST", "/api/users/${teacher.id}/files/$id/check", token = root).expect(200)
		fun photo(token: String = parent.token) = mvc.perform(get("/api/teachers/${teacher.id}/photo").header("Authorization", "Bearer $token")).andReturn().response
		val id = upload("PHOTO")
		assertEquals(404, photo().status)
		assertTrue(parent.find().single()["photoId"].isNull)
		check(id)
		assertEquals(200 to "image/jpeg", photo().let { it.status to it.contentType })
		assertEquals(id, parent.find().single()["photoId"].uuid())

		check(upload("ID_FRONT"))
		assertFalse(parent.open(teacher).body!!["idChecked"].asBoolean())
		check(upload("ID_BACK"))
		val profile = parent.open(teacher).body!!
		assertEquals(listOf(true, false), listOf(profile["idChecked"].asBoolean(), profile["degreeChecked"].asBoolean()))
		assertEquals(403, photo(teacher.token).status)
		api.call("PUT", "/api/users/${teacher.id}/status", mapOf("status" to "SUSPENDED"), root).expect(200)
		assertEquals(404, photo().status)
	}

	@Test
	fun `admins see where all teachers are`() {
		val parent = Parent(Location(20.0, 40.0))
		val teacher = Teacher(Location(20.00123, 40.00456)).home()
		val without = Teacher(parent.spot)
		fun map(query: String = "") = api.call("GET", "/api/teacher-locations$query", token = root).expect(200).body!!.values().associateBy { it["id"].uuid() }
		val all = map()
		val point = all.getValue(teacher.id)["places"].values().single()
		assertEquals(listOf("20.00123", "40.00456", "TEACHER_HOME"), listOf("lat", "lng", "place").map { point[it].asString() })
		assertTrue(all.getValue(without.id)["places"].isEmpty)
		assertFalse(parent.id in all)

		val center = api.createCenter("Map Center", root)
		without.save(listOf(mapOf("place" to "CENTER", "centerIds" to listOf(center))), emptyList()).expect(200)
		assertEquals("Map Center", map().getValue(without.id)["places"][0]["center"]["name"].asString())

		api.call("PUT", "/api/users/${teacher.id}/status", mapOf("status" to "SUSPENDED"), root).expect(200)
		assertTrue(teacher.id in map("?status=SUSPENDED&subject=MATH&grade=PREP_3&search=TEST"))
		for (other in listOf("status=ACTIVE", "subject=ARABIC", "grade=SEC_3", "search=nobody")) assertFalse(teacher.id in map("?$other"), other)
		assertTrue(api.call("GET", "/api/teacher-locations/map-settings", token = root).expect(200).body!!["googleMapsKey"].isNull)
		for (token in listOf(parent.token, without.token)) {
			for (path in listOf("", "/map-settings")) api.call("GET", "/api/teacher-locations$path", token = token).expect(403)
		}
	}

	@Test
	fun `refuses searches that do not make sense`() {
		val parent = Parent(Location(20.0, 38.0))
		val teacher = Teacher(parent.spot).home()
		fun get(query: String, token: String = parent.token) = api.call("GET", "/api/teachers$query", token = token)
		get("").expect(400, "INVALID_LOCATION")
		get("?lat=20").expect(400, "INVALID_LOCATION")
		get("?lat=91&lng=20").expect(400, "INVALID_LOCATION")
		get("?lat=NaN&lng=20").expect(400, "INVALID_LOCATION")
		get("?lat=x&lng=20").expect(400, "INVALID_PARAMETER")
		for (wrong in listOf("distanceKm=0", "distanceKm=101", "days=NOTHING", "place=NOTHING")) parent.search("&$wrong").expect(400, "INVALID_PARAMETER")
		parent.search("&size=101").expect(400, "INVALID_PAGE")
		parent.search(child = Parent(parent.spot).child).expect(404, "CHILD_NOT_FOUND")
		parent.open(teacher, "&lat=20").expect(400, "INVALID_LOCATION")
		get("/$UNKNOWN").expect(404, "USER_NOT_FOUND")
		get("/${parent.id}").expect(404, "USER_NOT_FOUND")
		get("?lat=20&lng=38", teacher.token).expect(403)
		get("/${teacher.id}", teacher.token).expect(403)
		teacher.save(listOf(mapOf("place" to "TEACHER_HOME", "lat" to 20)), emptyList()).expect(400, "INVALID_LOCATION")
		teacher.save(listOf(mapOf("place" to "TEACHER_HOME", "lat" to 91, "lng" to 20)), emptyList()).expect(400, "VALIDATION_FAILED")
	}
}
