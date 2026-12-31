package com.elmistr.backend

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import java.time.LocalDate
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import java.util.UUID

/** What is deleted stays in the database, and nothing shows it any more. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(FakeSenderConfig::class)
@ActiveProfiles("test")
class KeptRecordsTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	private val api by lazy { ApiClient(mvc, json) }
	private val root by lazy { api.root() }

	private class Person(val id: UUID, val token: String)

	private fun signIn(role: String): Person {
		val email = Unique.email()
		val id = api.createUser(role, email, token = root).expect(201).userId
		return Person(id, api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access)
	}

	private fun child(parent: Person, grade: String = "PREP_3", name: String = "Omar") = mapOf("firstName" to name, "lastName" to "Hassan", "grade" to grade, "schoolType" to "ARABIC")
		.let { api.call("POST", "/api/me/children", it, parent.token) }
	private fun Reply.id() = expect(201).body!!["id"].uuid()
	private fun count(sql: String, vararg values: Any): Int = db.queryForObject("select count(*) from $sql", Int::class.java, *values.map { "$it" }.toTypedArray())!!
	private fun deletedBy(table: String, id: UUID): UUID? =
		db.queryForList("select updated_by from $table where id = ? and deleted_at is not null", String::class.java, "$id").singleOrNull()?.let(UUID::fromString)
	private fun total(path: String, token: String = root) = api.call("GET", path, token = token).expect(200).body!!["totalItems"].asInt()

	private inner class Lesson(val teacher: Person, val center: UUID, seats: Int = 5) {
		val season: UUID
		val group: UUID

		init {
			api.call("PATCH", "/api/me/teacher/profile", mapOf("grades" to listOf("PREP_3")), teacher.token).expect(200)
			api.call("PUT", "/api/centers/$center/teachers/${teacher.id}", token = root).expect(200)
			val dates = mapOf("startDate" to "${LocalDate.now()}", "endDate" to "${LocalDate.now().plusDays(90)}")
			season = api.call("POST", "/api/me/teacher/seasons", dates, teacher.token).id()
			group = api.call("POST", "/api/me/teacher/seasons/$season/groups", mapOf(
				"name" to "A", "grade" to "PREP_3", "place" to "CENTER", "seats" to seats,
				"slotIds" to api.slotIds(season, listOf(mapOf("day" to "SUNDAY", "startTime" to "17:00", "minutes" to 60), mapOf("day" to "MONDAY", "startTime" to "17:00", "minutes" to 60)), teacher.token),
			), teacher.token).id()
		}

		fun assign(vararg children: UUID) =
			api.call("PUT", "/api/me/teacher/groups/$group/students", mapOf("students" to children.map { mapOf("kind" to "CHILD", "id" to it) }), teacher.token)
	}

	@Test
	fun `a deleted child disappears from groups, lists and counts, but the record stays`() {
		val parent = signIn("USER")
		val center = api.createCenter("Kept child", root)
		val lesson = Lesson(signIn("TEACHER"), center)
		val teacher = lesson.teacher
		val child = child(parent).id()
		api.call("PUT", "/api/children/$child/teachers/${teacher.id}", token = root).expect(200)
		api.call("PUT", "/api/children/$child/centers/$center", token = root).expect(200)
		lesson.assign(child).expect(200)
		val desk = Unique.email().also { api.createCenterAccount(center, it, root).expect(201) }
		val deskToken = api.call("POST", "/api/auth/login", mapOf("identifier" to desk, "password" to ApiClient.PASSWORD)).expect(200).access
		fun lists() = listOf(
			total("/api/centers/$center/students"), total("/api/users/${teacher.id}/students"), total("/api/me/students", teacher.token), total("/api/me/students", deskToken),
			total("/api/me/teacher/seasons/${lesson.season}/students", teacher.token), total("/api/me/children", parent.token),
			api.call("GET", "/api/centers/$center", token = root).body!!["studentCount"].asInt(),
			api.call("GET", "/api/me/center", token = deskToken).body!!["studentCount"].asInt(),
			api.call("GET", "/api/me/teacher/groups/${lesson.group}", token = teacher.token).expect(200).body!!["students"].size(),
			api.call("GET", "/api/users/${parent.id}/children", token = root).body!!.size(),
		)
		assertEquals(List(10) { 1 }, lists())

		api.call("DELETE", "/api/me/children/$child", token = parent.token).expect(200)
		assertEquals(List(10) { 0 }, lists())
		for (path in listOf("children/$child", "children/$child/memberships", "children/$child/study-groups", "audit/CHILD/$child")) {
			api.call("GET", "/api/$path", token = root).expect(404, "CHILD_NOT_FOUND")
		}
		api.call("PUT", "/api/children/$child/centers/$center", token = root).expect(404, "CHILD_NOT_FOUND")
		api.call("DELETE", "/api/me/children/$child", token = parent.token).expect(404, "CHILD_NOT_FOUND")
		lesson.assign(child).expect(404, "NOT_YOUR_STUDENT")

		assertEquals(parent.id, deletedBy("children", child))
		assertEquals(
			listOf(1, 1, 1),
			listOf(count("child_teachers where child_id = ?", child), count("child_centers where child_id = ?", child), count("group_students where child_id = ? and left_at is not null", child)),
		)
	}

	@Test
	fun `deleted groups, seasons and centers stay with their slots and images`() {
		val center = api.createCenter("Kept center", root)
		val lesson = Lesson(signIn("TEACHER"), center)
		val teacher = lesson.teacher
		// The teacher leaves, but the group still meets there.
		api.call("DELETE", "/api/centers/$center/teachers/${teacher.id}", token = root).expect(200)
		api.call("DELETE", "/api/centers/$center", token = root).expect(409, "CENTER_IN_USE")
		db.update("insert into center_media (id, center_id, kind, storage_key, content_type, size_bytes, uploaded_at, created_at, updated_at) values (?, ?, 'IMAGE', 'kept', 'image/jpeg', 1, current_timestamp, current_timestamp, current_timestamp)", "${UUID.randomUUID()}", "$center")

		api.call("DELETE", "/api/me/teacher/groups/${lesson.group}", token = teacher.token).expect(200)
		assertEquals(0, api.call("GET", "/api/me/teacher/seasons/${lesson.season}", token = teacher.token).expect(200).body!!["groups"].size())
		// Its time is free again.
		val free = api.call("GET", "/api/me/teacher/seasons/${lesson.season}/slots", token = teacher.token).expect(200).body!!.values()
		assertTrue(free.size == 2 && free.all { it["group"].isNull })
		val again = mapOf("name" to "A", "grade" to "PREP_3", "place" to "CENTER", "seats" to 5, "slotIds" to listOf(free.first { it["day"].asString() == "SUNDAY" }["id"].asString()))
		api.call("PUT", "/api/centers/$center/teachers/${teacher.id}", token = root).expect(200)
		val second = api.call("POST", "/api/me/teacher/seasons/${lesson.season}/groups", again, teacher.token).id()
		api.call("DELETE", "/api/me/teacher/groups/$second", token = teacher.token).expect(200)

		api.call("DELETE", "/api/me/teacher/seasons/${lesson.season}", token = teacher.token).expect(200)
		assertEquals(0, api.call("GET", "/api/me/teacher/seasons", token = teacher.token).expect(200).body!!.size())
		api.call("GET", "/api/me/teacher/seasons/${lesson.season}", token = teacher.token).expect(404, "SEASON_NOT_FOUND")
		// So are its dates.
		val dates = mapOf("startDate" to "${LocalDate.now()}", "endDate" to "${LocalDate.now().plusDays(90)}")
		api.call("POST", "/api/me/teacher/seasons", dates, teacher.token).expect(201)

		api.call("DELETE", "/api/centers/$center/teachers/${teacher.id}", token = root).expect(200)
		api.call("DELETE", "/api/centers/$center", token = root).expect(200)
		api.call("GET", "/api/centers/$center", token = root).expect(404, "CENTER_NOT_FOUND")
		assertEquals(0, total("/api/centers?search=kept center"))
		assertEquals(0, total("/api/centers/options?search=kept center"))
		api.call("PUT", "/api/centers/$center/teachers/${teacher.id}", token = root).expect(404, "CENTER_NOT_FOUND")
		api.createCenterAccount(center, Unique.email(), root).expect(404, "CENTER_NOT_FOUND")

		assertEquals(listOf(teacher.id, teacher.id), listOf(deletedBy("teaching_groups", lesson.group), deletedBy("seasons", lesson.season)))
		assertTrue(deletedBy("centers", center) != null)
		assertEquals(listOf(2, 1), listOf(count("group_slots where group_id = ?", lesson.group), count("center_media where center_id = ?", center)))
	}

	@Test
	fun `adding a deleted grade or subject again brings it back`() {
		for ((path, table, code) in listOf(Triple("grades", "grades", "GRADE"), Triple("subjects", "subjects", "SUBJECT"))) {
			fun entry(name: String) = mapOf("code" to "KEPT", "nameEn" to name, "nameAr" to "اختبار", "sortOrder" to 700)
			val id = api.call("POST", "/api/$path", entry("Old"), root).id()
			api.call("PATCH", "/api/$path/$id", mapOf("active" to false), root).expect(200)
			api.call("DELETE", "/api/$path/$id", token = root).expect(200)
			assertTrue(deletedBy(table, id) != null)
			api.call("PATCH", "/api/$path/$id", mapOf("active" to true), root).expect(404, "${code}_NOT_FOUND")
			assertEquals(0, total("/api/$path?search=kept"))
			assertTrue(api.call("GET", "/api/$path/options", token = root).body!!.values().none { it["code"].asString() == "KEPT" })

			val back = api.call("POST", "/api/$path", entry("New"), root).expect(201).body!!
			assertEquals(listOf("$id", "New", "true"), listOf("id", "nameEn", "active").map { back[it].asString() })
			assertEquals("New", api.call("GET", "/api/$path/$id", token = root).expect(200).body!!["nameEn"].asString())
			api.call("POST", "/api/$path", entry("New"), root).expect(409, "${code}_CODE_IN_USE")
			api.call("DELETE", "/api/$path/$id", token = root).expect(200)
		}
	}

	private fun deleted(kind: String, search: String = "", token: String = root, language: String = "en") =
		api.call("GET", "/api/deleted/$kind?size=100&search=$search", token = token, language = language).expect(200).body!!["items"].values().toList()
	private fun restore(kind: String, id: UUID, token: String = root) = api.call("POST", "/api/deleted/$kind/$id/restore", token = token)

	@Test
	fun `an admin restores a child with its teachers and centers, but not its groups`() {
		val admin = signIn("ADMIN")
		val parent = signIn("USER")
		val center = api.createCenter("Restore child", root)
		val lesson = Lesson(signIn("TEACHER"), center)
		val grade = api.call("POST", "/api/grades", mapOf("code" to "BACK", "nameEn" to "Back", "nameAr" to "عودة", "sortOrder" to 900), root).id()
		val child = child(parent, "BACK").id()
		api.call("PUT", "/api/children/$child/teachers/${lesson.teacher.id}", token = root).expect(200)
		api.call("PUT", "/api/children/$child/centers/$center", token = root).expect(200)
		restore("CHILD", child, admin.token).expect(404, "CHILD_NOT_FOUND")
		api.call("DELETE", "/api/me/children/$child", token = parent.token).expect(200)
		api.call("DELETE", "/api/grades/$grade", token = root).expect(200)

		val listed = deleted("CHILD", "omar", admin.token).single { it["id"].uuid() == child }
		assertEquals(listOf("Omar Hassan", "Test User", "Test User"), listOf(listed["name"], listed["owner"]["fullName"], listed["deletedBy"]["fullName"]).map { it.asString() })
		assertTrue(java.time.Duration.between(java.time.Instant.parse(listed["deletedAt"].asString()), java.time.Instant.now()).abs().toMinutes() < 5)
		assertTrue(deleted("CHILD", "nobody at all").isEmpty())
		assertEquals("عودة", deleted("GRADE", "BACK", language = "ar").single { it["id"].uuid() == grade }["name"].asString())

		restore("CHILD", child, admin.token).expect(409, "RESTORE_GRADE_FIRST")
		assertTrue(deletedBy("children", child) != null)
		restore("GRADE", grade, admin.token).expect(200)
		restore("CHILD", child, admin.token).expect(200)
		restore("CHILD", child, admin.token).expect(404, "CHILD_NOT_FOUND")
		assertTrue(deleted("CHILD").none { it["id"].uuid() == child })
		assertEquals(1, total("/api/me/children", parent.token))
		assertEquals(listOf(1, 1), listOf(total("/api/centers/$center/students"), total("/api/users/${lesson.teacher.id}/students")))
		fun last(kind: String, id: UUID) = api.call("GET", "/api/audit/$kind/$id/log", token = root).expect(200).body!!["items"][0]
		assertEquals("RESTORED" to admin.id, last("CHILD", child).let { it["action"].asString() to it["by"]["id"].uuid() })
		for ((kind, id, field) in listOf(Triple("USER", parent.id, "children"), Triple("USER", lesson.teacher.id, "students"), Triple("CENTER", center, "students"))) {
			val change = last(kind, id)["changes"][0]
			assertEquals(field to "Omar Hassan", change["field"].asString() to change["added"][0].asString())
		}
	}

	@Test
	fun `a season, its group and their center are restored in that order`() {
		val center = api.createCenter("Restore center", root)
		val desk = api.createCenterAccount(center, Unique.email(), root).expect(201).userId
		val lesson = Lesson(signIn("TEACHER"), center)
		val teacher = lesson.teacher
		fun own(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/teacher/$path", body, teacher.token)
		own("DELETE", "groups/${lesson.group}").expect(200)
		own("DELETE", "seasons/${lesson.season}").expect(200)
		api.call("DELETE", "/api/centers/$center/teachers/${teacher.id}", token = root).expect(200)
		api.call("DELETE", "/api/centers/$center", token = root).expect(200)
		val group = deleted("GROUP").single { it["id"].uuid() == lesson.group }
		assertEquals(listOf("A", "Test User", "${LocalDate.now()}"), listOf(group["name"], group["owner"]["fullName"], group["startDate"]).map { it.asString() })
		assertTrue(deleted("SEASON", "test user").single { it["id"].uuid() == lesson.season }["name"].isNull)

		restore("GROUP", lesson.group).expect(409, "RESTORE_SEASON_FIRST")
		val dates = mapOf("startDate" to "${LocalDate.now()}", "endDate" to "${LocalDate.now().plusDays(9)}")
		val other = own("POST", "seasons", dates).id()
		restore("SEASON", lesson.season).expect(409, "RESTORE_DATES_TAKEN")
		own("DELETE", "seasons/$other").expect(200)
		restore("SEASON", lesson.season).expect(200)
		restore("GROUP", lesson.group).expect(409, "RESTORE_CENTER_FIRST")
		restore("CENTER", center).expect(200)
		val accounts = api.call("GET", "/api/centers/$center/accounts", token = root).expect(200).body!!
		assertEquals(listOf("$desk", "SUSPENDED"), listOf("id", "status").map { accounts[0][it].asString() })

		api.call("PUT", "/api/centers/$center/teachers/${teacher.id}", token = root).expect(200)
		val monday = own("GET", "seasons/${lesson.season}/slots").expect(200).body!!.values().first { it["day"].asString() == "MONDAY" }["id"].asString()
		own("PUT", "slots/$monday", mapOf("day" to "MONDAY", "startTime" to "17:30", "minutes" to 60)).expect(200)
		val sameTime = mapOf("name" to "B", "grade" to "PREP_3", "place" to "CENTER", "seats" to 5, "slotIds" to listOf(monday))
		val busy = own("POST", "seasons/${lesson.season}/groups", sameTime).id()
		assertEquals("B now has a lesson at the same time, so this group cannot be restored", restore("GROUP", lesson.group).expect(409, "RESTORE_SLOT_TAKEN").body!!["message"].asString())
		own("DELETE", "groups/$busy").expect(200)
		restore("GROUP", lesson.group).expect(200)
		val back = own("GET", "groups/${lesson.group}").expect(200).body!!["group"]
		assertEquals(listOf(2, "Restore center"), listOf(back["slots"].size(), back["center"]["name"].asString()))
		// The free slots that took their place are gone.
		assertTrue(own("GET", "seasons/${lesson.season}/slots").expect(200).body!!.values().let { all -> all.size == 2 && all.all { it["group"]["name"].asString() == "A" } })
	}

	@Test
	fun `only those with the permission see and restore deleted records`() {
		for (role in listOf("USER", "TEACHER")) {
			val token = signIn(role).token
			api.call("GET", "/api/deleted/CENTER", token = token).expect(403)
			restore("CENTER", UNKNOWN, token).expect(403)
		}
		restore("CENTER", UNKNOWN).expect(404, "CENTER_NOT_FOUND")
		restore("SEASON", UNKNOWN).expect(404, "SEASON_NOT_FOUND")
		restore("GROUP", UNKNOWN).expect(404, "GROUP_NOT_FOUND")
		api.call("GET", "/api/deleted/USER", token = root).expect(400)
		for (kind in listOf("CENTER", "SUBJECT")) deleted(kind)
	}

	@Test
	fun `nothing can be added to a record at the moment it is deleted`() {
		val pool = Executors.newFixedThreadPool(2)
		fun both(delete: () -> Reply, add: () -> Reply): Pair<Int, Int> =
			pool.invokeAll(listOf(Callable { delete().status }, Callable { add().status })).map { it.get() }.let { it[0] to it[1] }
		try {
			val parent = signIn("USER")
			val lesson = Lesson(signIn("TEACHER"), api.createCenter("Race", root))
			repeat(6) { round ->
				val center = api.createCenter("Race $round", root)
				val teachers = both({ api.call("DELETE", "/api/centers/$center", token = root) }, { api.call("PUT", "/api/centers/$center/teachers/${lesson.teacher.id}", token = root) })
				assertTrue(teachers in setOf(200 to 404, 200 to 400, 409 to 200), "center and teacher: $teachers")

				val other = api.createCenter("Race student $round", root)
				val students = both({ api.call("DELETE", "/api/centers/$other", token = root) }, { api.call("PUT", "/api/users/${parent.id}/centers/$other", token = root) })
				assertTrue(students in setOf(200 to 404, 409 to 200), "center and student: $students")

				val code = "RACE_$round"
				val grade = api.call("POST", "/api/grades", mapOf("code" to code, "nameEn" to code, "nameAr" to code, "sortOrder" to 800), root).id()
				val chosen = both({ api.call("DELETE", "/api/grades/$grade", token = root) }, { child(parent, code, "Mona $round") })
				assertTrue(chosen in setOf(200 to 400, 409 to 201), "grade and child: $chosen")

				val child = child(parent, name = "Omar $round").id()
				api.call("PUT", "/api/children/$child/teachers/${lesson.teacher.id}", token = root).expect(200)
				// Whoever comes first, the child is not in the group afterwards.
				val seat = both({ api.call("DELETE", "/api/me/children/$child", token = parent.token) }, { lesson.assign(child) })
				assertTrue(seat in setOf(200 to 404, 200 to 200), "child and seat: $seat")
				val group = api.call("GET", "/api/me/teacher/groups/${lesson.group}", token = lesson.teacher.token).expect(200).body!!
				assertEquals(0, group["students"].size())
				assertEquals(0, count("group_students where child_id = ? and left_at is null", child))
			}
		} finally {
			pool.shutdown()
		}
	}
}
