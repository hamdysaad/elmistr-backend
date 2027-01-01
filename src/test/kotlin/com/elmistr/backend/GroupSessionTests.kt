package com.elmistr.backend

import com.elmistr.backend.entities.Season
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

@SpringBootTest
@AutoConfigureMockMvc
@Import(FakeSenderConfig::class)
@ActiveProfiles("test")
class GroupSessionTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	private val api by lazy { ApiClient(mvc, json) }
	private val root by lazy { api.root() }
	private val today = Season.today()

	private class Person(val id: UUID, val token: String)
	private class Child(val id: UUID, val parent: Person)

	private fun signIn(email: String): String =
		api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
	private fun person(role: String): Person {
		val email = Unique.email()
		return Person(api.createUser(role, email, token = root).expect(201).userId, signIn(email))
	}

	/** A teacher with a season of now, who teaches at one center and at students' homes. */
	private inner class Teacher {
		val me = person("TEACHER")
		val center = api.createCenter("El Nour", root)
		val season: UUID

		init {
			api.call("PATCH", "/api/me/teacher/profile", mapOf("grades" to listOf("PREP_3")), me.token).expect(200)
			price(180)
			season = call("POST", "seasons", mapOf("startDate" to "${today.minusDays(30)}", "endDate" to "${today.plusDays(100)}")).expect(201).body!!["id"].uuid()
		}

		fun price(one: Int) {
			val places = listOf(mapOf("place" to "CENTER", "centerIds" to listOf(center)), mapOf("place" to "STUDENT_HOME", "maxDistanceKm" to 5))
			val price = mapOf("grade" to "PREP_3", "place" to "CENTER", "oneSession" to one, "severalSessions" to one, "term" to one, "fullYear" to one)
			api.call("PUT", "/api/me/teacher/places-and-prices", mapOf("places" to places, "prices" to listOf(price)), me.token).expect(200)
		}
		fun call(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/teacher/$path", body, me.token)
		fun weekly(time: String, daysFromNow: Long = 0) = mapOf("day" to today.plusDays(daysFromNow).dayOfWeek.name, "startTime" to time, "minutes" to 60)
		fun group(name: String, vararg slots: Map<String, Any>, place: String = "CENTER") = call(
			"POST", "seasons/$season/groups", mapOf("name" to name, "grade" to "PREP_3", "place" to place, "seats" to 12, "slotIds" to api.slotIds(season, slots.toList(), me.token)),
		).expect(201).body!!["id"].uuid()
		fun child(firstName: String): Child {
			val parent = person("USER")
			val body = mapOf("firstName" to firstName, "lastName" to "Hassan", "grade" to "PREP_3", "schoolType" to "ARABIC")
			val id = api.call("POST", "/api/me/children", body, parent.token).expect(201).body!!["id"].uuid()
			api.call("PUT", "/api/children/$id/teachers/${me.id}", token = root).expect(200)
			return Child(id, parent)
		}
		fun assign(group: UUID, vararg children: Child) =
			call("PUT", "groups/$group/students", mapOf("students" to children.map { mapOf("kind" to "CHILD", "id" to it.id) })).expect(200)
		fun start(group: UUID, time: String) = call("POST", "groups/$group/sessions", mapOf("startTime" to time))
		fun started(group: UUID, time: String) = start(group, time).expect(201).body!!["session"]["id"].uuid()
		fun mark(session: UUID, vararg marks: Pair<Child, String>, note: String? = null) = call(
			"PUT", "sessions/$session/attendance",
			mapOf("students" to marks.map { (child, came) -> mapOf("kind" to "CHILD", "id" to child.id, "attendance" to came, "note" to note) }),
		)
		fun end(session: UUID) = call("POST", "sessions/$session/end")
		fun today() = call("GET", "sessions/today").expect(200).body!!.values().toList()
		fun list(query: String = "") = call("GET", "sessions$query").expect(200).body!!["items"].values().map { it["id"].uuid() }
	}

	private fun JsonNode.text(vararg fields: String) = fields.map { this[it].asString() }
	private fun counts(session: JsonNode) = session.text("studentCount", "presentCount", "lateCount", "absentCount")

	@Test
	fun `a teacher lists and filters their own groups and sessions`() {
		val teacher = Teacher()
		val other = Teacher()
		val first = teacher.group("Prep 3 A", teacher.weekly("10:00"))
		val second = teacher.group("Private", teacher.weekly("12:00"), place = "STUDENT_HOME")
		other.group("Prep 3 other", other.weekly("10:00"))
		val omar = teacher.child("Omar")
		teacher.assign(first, omar)
		val session = teacher.started(first, "10:00")
		teacher.mark(session, omar to "PRESENT").expect(200)
		teacher.end(session).expect(200)
		fun groups(query: String = "") = teacher.call("GET", "groups$query").expect(200).body!!["items"].values().toList()
		fun ids(query: String) = groups(query).map { it["group"]["id"].uuid() }

		assertEquals(listOf(first, second), groups().map { it["group"]["id"].uuid() })
		val shown = groups("?search=prep").single()
		assertEquals(listOf("Prep 3 A", "1"), shown["group"].text("name", "studentCount"))
		assertEquals(listOf("1", "100"), shown["progress"].text("sessionCount", "attendancePercent"))
		assertEquals(listOf(listOf(second, first), listOf(first, second), emptyList(), emptyList()), listOf("?sort=name,desc", "?seasonId=${teacher.season}&grade=PREP_3&status=OPEN", "?status=SAVED", "?seasonId=${other.season}").map(::ids))

		val seasons = teacher.call("GET", "groups/seasons").expect(200).body!!["items"].values()
		assertEquals(listOf(teacher.season), seasons.map { it["season"]["id"].uuid() })
		assertEquals(0, teacher.call("GET", "groups/seasons?id=${other.season}").expect(200).body!!["totalItems"].asInt())

		assertEquals(listOf(1, 0, 1, 0, 1, 0), listOf("search=prep", "search=private", "grade=PREP_3", "grade=PREP_2", "from=$today&to=$today", "from=${today.plusDays(1)}").map { teacher.list("?$it").size })
		val parent = person("USER")
		for (path in listOf("groups", "groups/seasons", "sessions")) api.call("GET", "/api/me/teacher/$path", token = parent.token).expect(403)
	}

	@Test
	fun `a teacher starts a session, takes attendance and ends it`() {
		val teacher = Teacher()
		val (omar, nour) = listOf("Omar", "Nour").map(teacher::child)
		val group = teacher.group("Prep 3 A", teacher.weekly("10:00"), teacher.weekly("12:00", daysFromNow = 1))
		teacher.assign(group, omar, nour)
		val planned = teacher.today().single()
		assertEquals(listOf("10:00", "60", "2"), planned.text("startTime", "minutes", "studentCount"))
		assertTrue(planned["session"].isNull)

		val started = teacher.start(group, "10:00").expect(201).body!!
		val id = started["session"]["id"].uuid()
		assertEquals(listOf("$today", "10:00", "RUNNING"), started["session"].text("date", "startTime", "status"))
		assertEquals(listOf("Nour Hassan", "Omar Hassan"), started["students"].values().map { it["fullName"].asString() })
		assertTrue(started["students"].values().all { it["attendance"].isNull && it["pricePerSession"].asInt() == 180 })
		assertEquals(id, teacher.today().single()["session"]["id"].uuid())

		teacher.end(id).expect(409, "ATTENDANCE_MISSING")
		teacher.mark(id, omar to "ABSENT", note = " Ill ").expect(200)
		teacher.end(id).expect(409, "ATTENDANCE_MISSING")
		// A correction, and those left out stay as they are.
		val marked = teacher.mark(id, nour to "LATE").expect(200).body!!
		assertEquals(listOf("LATE", "ABSENT"), marked["students"].values().map { it["attendance"].asString() })
		assertEquals("Ill", marked["students"][1]["note"].asString())
		teacher.mark(id, omar to "PRESENT").expect(200)

		val ended = teacher.end(id).expect(200).body!!["session"]
		assertEquals("ENDED", ended["status"].asString())
		assertEquals(listOf("2", "1", "1", "0"), counts(ended))
		for (refused in listOf(teacher.end(id), teacher.call("DELETE", "sessions/$id"))) refused.expect(409, "SESSION_ENDED")
		// It can still be corrected, but nobody can be added.
		val late = teacher.child("Ziad")
		teacher.assign(group, omar, nour, late)
		teacher.mark(id, late to "PRESENT").expect(404, "NOT_YOUR_STUDENT")
		assertEquals(listOf("2", "0", "1", "1"), counts(teacher.mark(id, omar to "ABSENT").expect(200).body!!["session"]))
		db.update("update seasons set end_date = ? where id = ?", today.minusDays(1), "${teacher.season}")
		teacher.mark(id, omar to "PRESENT").expect(409, "SEASON_ENDED")
		db.update("update seasons set end_date = ? where id = ?", today.plusDays(100), "${teacher.season}")
		teacher.start(group, "10:00").expect(409, "SESSION_ALREADY_HELD")
	}

	@Test
	fun `only a slot of today can be started, and one session at a time`() {
		val teacher = Teacher()
		val group = teacher.group("Prep 3 A", teacher.weekly("10:00"), teacher.weekly("12:00", daysFromNow = 1), mapOf("date" to "$today", "startTime" to "14:00", "minutes" to 60))
		val other = teacher.group("Prep 3 B", teacher.weekly("16:00"))
		assertEquals(listOf("10:00", "14:00", "16:00"), teacher.today().map { it["startTime"].asString() })
		for (time in listOf("12:00", "10:01")) teacher.start(group, time).expect(409, "SESSION_NOT_TODAY")
		teacher.call("POST", "groups/$group/sessions", emptyMap<String, Any>()).expect(400, "VALIDATION_FAILED")

		val first = teacher.started(group, "10:00")
		assertTrue("Prep 3 A" in teacher.start(other, "16:00").expect(409, "SESSION_RUNNING").body!!["message"].asString())
		// Started by mistake, so the slot is free again.
		teacher.call("DELETE", "sessions/$first").expect(200)
		teacher.call("GET", "sessions/$first").expect(404, "SESSION_NOT_FOUND")
		assertEquals(1, db.queryForObject("select count(*) from group_sessions where id = ? and deleted_at is not null", Int::class.java, "$first"))
		teacher.end(teacher.started(group, "10:00")).expect(200)
		teacher.end(teacher.started(group, "14:00")).expect(200)
		val running = teacher.started(other, "16:00")
		assertEquals(3, teacher.list().size)
		assertEquals(listOf(running), teacher.list("?status=RUNNING"))
		assertEquals(2, teacher.list("?groupId=$group&seasonId=${teacher.season}").size)
		assertEquals(0, teacher.list("?seasonId=${UUID.randomUUID()}").size)
		assertEquals(listOf(running), teacher.list("?size=1"))
	}

	@Test
	fun `two starts at once make one session`() {
		val teacher = Teacher()
		val group = teacher.group("Prep 3 A", teacher.weekly("10:00"))
		val pool = Executors.newFixedThreadPool(4)
		try {
			val statuses = pool.invokeAll(List(4) { Callable { teacher.start(group, "10:00").status } }).map { it.get() }.sorted()
			assertEquals(listOf(201, 409, 409, 409), statuses)
		} finally {
			pool.shutdownNow()
		}
	}

	@Test
	fun `the history keeps the students, price and time of that day`() {
		val teacher = Teacher()
		val (omar, nour, late) = listOf("Omar", "Nour", "Ziad").map(teacher::child)
		val group = teacher.group("Prep 3 A", teacher.weekly("10:00"))
		teacher.assign(group, omar, nour)
		val id = teacher.started(group, "10:00")
		// Someone who joins during the session, and someone who was never in the group.
		teacher.mark(id, late to "PRESENT").expect(404, "NOT_YOUR_STUDENT")
		teacher.assign(group, omar, nour, late)
		teacher.mark(id, omar to "PRESENT", nour to "ABSENT", late to "LATE").expect(200)
		// The season can end while a session is still running.
		db.update("update seasons set end_date = ? where id = ?", today.minusDays(1), "${teacher.season}")
		assertEquals(listOf(id), teacher.today().map { it["session"]["id"].uuid() })
		val before = teacher.end(id).expect(200).body!!
		db.update("update seasons set end_date = ? where id = ?", today.plusDays(100), "${teacher.season}")

		teacher.price(300)
		teacher.call("PATCH", "groups/$group", mapOf("slotIds" to api.slotIds(teacher.season, listOf(teacher.weekly("20:00")), teacher.me.token))).expect(200)
		teacher.assign(group)
		api.call("DELETE", "/api/me/children/${omar.id}", token = omar.parent.token).expect(200)
		assertEquals(before, teacher.call("GET", "sessions/$id").expect(200).body)
		assertEquals(listOf("10:00", "20:00"), teacher.today().map { it["startTime"].asString() })

		teacher.call("DELETE", "groups/$group").expect(409, "GROUP_HAS_SESSIONS")
		teacher.call("PATCH", "seasons/${teacher.season}", mapOf("startDate" to "${today.plusDays(1)}")).expect(409, "SEASON_HAS_SESSIONS")
		val history = teacher.call("GET", "students/${omar.id}/attendance").expect(200).body!!
		assertEquals(listOf("1", "0", "0"), history.text("presentCount", "lateCount", "absentCount"))
	}

	@Test
	fun `parents see the attendance of their own children without notes`() {
		val teacher = Teacher()
		val (omar, nour) = listOf("Omar", "Nour").map(teacher::child)
		val group = teacher.group("Prep 3 A", teacher.weekly("10:00"), teacher.weekly("12:00"))
		teacher.assign(group, omar, nour)
		for ((time, came) in listOf("10:00" to "ABSENT", "12:00" to "PRESENT")) {
			val id = teacher.started(group, time)
			teacher.mark(id, omar to came, nour to "PRESENT", note = "For me").expect(200)
			teacher.end(id).expect(200)
		}
		fun see(path: String, by: Person) = api.call("GET", "/api/$path", token = by.token)
		val seen = see("me/children/${omar.id}/attendance", omar.parent).expect(200).body!!
		assertEquals(listOf("1", "0", "1"), seen.text("presentCount", "lateCount", "absentCount"))
		val sessions = seen["sessions"]["items"].values()
		assertEquals(listOf("12:00" to "PRESENT", "10:00" to "ABSENT"), sessions.map { it["startTime"].asString() to it["attendance"].asString() })
		assertTrue(sessions.all { it["note"].isNull && it["teacher"]["id"].uuid() == teacher.me.id && it["group"]["name"].asString() == "Prep 3 A" })
		assertEquals(2, see("me/children/${omar.id}/attendance?size=1", omar.parent).body!!["sessions"]["totalPages"].asInt())
		see("me/children/${omar.id}/attendance", nour.parent).expect(404, "CHILD_NOT_FOUND")
		assertEquals(0, see("me/attendance", omar.parent).expect(200).body!!["sessions"]["totalItems"].asInt())

		val admin = person("ADMIN")
		assertEquals("For me", see("children/${omar.id}/attendance", admin).expect(200).body!!["sessions"]["items"][0]["note"].asString())
		see("users/${omar.parent.id}/attendance", admin).expect(200)
		see("children/${omar.id}/attendance", omar.parent).expect(403)
		see("children/${UUID.randomUUID()}/attendance", admin).expect(404, "CHILD_NOT_FOUND")
	}

	@Test
	fun `quiz, behavior and the report reach each parent only when it is sent`() {
		val teacher = Teacher()
		val (omar, nour, ziad) = listOf("Omar", "Nour", "Ziad").map(teacher::child)
		val group = teacher.group("Prep 3 A", teacher.weekly("10:00"), teacher.weekly("12:00"))
		teacher.assign(group, omar, nour, ziad)
		val id = teacher.started(group, "10:00")
		fun save(what: String, field: String, vararg values: Pair<Child, Any?>, extra: Map<String, Any?> = emptyMap(), list: String = "students") =
			teacher.call("PUT", "sessions/$id/$what", mapOf(list to values.map { (child, value) -> mapOf("kind" to "CHILD", "id" to child.id, field to value) }) + extra)
		fun seen(child: Child) = api.call("GET", "/api/me/children/${child.id}/attendance?teacherId=${teacher.me.id}", token = child.parent.token).expect(200).body!!

		val quiz = save("quiz", "mark", omar to 8, nour to 7, ziad to 5, extra = mapOf("title" to " Triangles ")).expect(200).body!!
		assertEquals(listOf("Triangles", "6.7"), quiz["session"].text("quizTitle", "quizAverage"))
		save("quiz", "mark", omar to 11).expect(400, "VALIDATION_FAILED")
		assertTrue(save("quiz", "mark", ziad to null).expect(200).body!!["students"][2]["mark"].isNull)
		save("behavior", "behavior", omar to "GREAT", nour to "NEEDS_CARE", ziad to "GOOD").expect(200)
		assertEquals(listOf("1", "0", "1"), save("behavior", "behavior", ziad to null).expect(200).body!!["session"].text("greatCount", "goodCount", "needsCareCount"))
		fun homework(child: Child, status: String?, note: String?) =
			teacher.call("PUT", "sessions/$id/homework", mapOf("students" to listOf(mapOf("kind" to "CHILD", "id" to child.id, "status" to status, "note" to note))))
		fun behaved(child: Child, behavior: String, note: String?) =
			teacher.call("PUT", "sessions/$id/behavior", mapOf("students" to listOf(mapOf("kind" to "CHILD", "id" to child.id, "behavior" to behavior, "note" to note))))
		homework(nour, "MISSING", " ").expect(200)
		val checked = homework(omar, "NOT_DONE", " Forgot the book ").expect(200).body!!["students"].values().associateBy { it["id"].uuid() }
		assertEquals(listOf("NOT_DONE", "Forgot the book"), checked.getValue(omar.id).text("homeworkStatus", "homeworkNote"))
		assertEquals("MISSING", checked.getValue(nour.id)["homeworkStatus"].asString())
		assertTrue(checked.getValue(nour.id)["homeworkNote"].isNull && checked.getValue(ziad.id)["homeworkStatus"].isNull)
		homework(omar, "SOMETIMES", null).expect(400, "VALIDATION_FAILED")
		homework(omar, "DONE", "x".repeat(501)).expect(400, "VALIDATION_FAILED")
		behaved(omar, "GREAT", "x".repeat(501)).expect(400, "VALIDATION_FAILED")
		assertEquals("Helped others", behaved(omar, "GREAT", "Helped others").expect(200).body!!["students"].values().single { it["id"].uuid() == omar.id }["behaviorNote"].asString())
		teacher.mark(id, omar to "PRESENT", nour to "LATE", ziad to "ABSENT").expect(200)
		teacher.end(id).expect(200)

		// Parents see nothing but the attendance yet.
		val before = seen(omar)
		assertEquals(listOf("1", "0"), before.text("presentCount", "greatCount"))
		assertTrue(before["quizAverage"].isNull)
		assertTrue(listOf("mark", "behavior", "behaviorNote", "homeworkStatus", "homeworkNote", "topic", "homework", "parentNote", "reportSentAt").all { before["sessions"]["items"][0][it].isNull })

		val report = mapOf("topic" to "Similar triangles", "homework" to "Page 42", "homeworkDue" to "${today.plusDays(4)}")
		save("report", "note", extra = report - "topic", list = "notes").expect(400, "VALIDATION_FAILED")
		save("report", "note", extra = report + ("homeworkDue" to "${today.minusDays(1)}"), list = "notes").expect(400, "INVALID_HOMEWORK_DATE")
		val sent = save("report", "note", omar to "Solved both proofs", extra = report, list = "notes").expect(200).body!!["session"]["reportSentAt"].asString()
		val after = seen(omar)
		assertEquals(listOf("8.0", "1"), after.text("quizAverage", "greatCount"))
		assertEquals(
			listOf("8", "GREAT", "Similar triangles", "Page 42", "${today.plusDays(4)}", "Solved both proofs"),
			after["sessions"]["items"][0].text("mark", "behavior", "topic", "homework", "homeworkDue", "parentNote"),
		)
		assertEquals(listOf("Helped others", "NOT_DONE", "Forgot the book"), after["sessions"]["items"][0].text("behaviorNote", "homeworkStatus", "homeworkNote"))
		assertTrue(seen(nour)["sessions"]["items"][0]["parentNote"].isNull)
		// A correction shows at once, and the report keeps its time.
		save("quiz", "mark", omar to 9).expect(200)
		assertEquals("9", seen(omar)["sessions"]["items"][0]["mark"].asString())
		assertEquals(sent, save("report", "note", extra = report, list = "notes").expect(200).body!!["session"]["reportSentAt"].asString())
		val other = Teacher()
		assertEquals(0, api.call("GET", "/api/me/children/${omar.id}/attendance?teacherId=${other.me.id}", token = omar.parent.token).expect(200).body!!["sessions"]["totalItems"].asInt())
		for (what in listOf("quiz", "behavior", "homework")) other.call("PUT", "sessions/$id/$what", mapOf("students" to listOf(mapOf("kind" to "CHILD", "id" to omar.id)))).expect(404, "SESSION_NOT_FOUND")
		other.call("PUT", "sessions/$id/report", report).expect(404, "SESSION_NOT_FOUND")

		// The numbers of the group, its students and the season. A running session does not count.
		teacher.started(group, "12:00")
		val details = teacher.call("GET", "groups/$group").expect(200).body!!
		assertEquals(listOf("1", "67"), details["progress"].text("sessionCount", "attendancePercent"))
		assertEquals(
			listOf(listOf("1", "1", "7.0"), listOf("1", "1", "9.0")),
			details["studentProgress"].values().take(2).map { it.text("attendedCount", "sessionCount", "quizAverage") },
		)
		assertEquals(listOf("0", "1"), details["studentProgress"][2].text("attendedCount", "sessionCount"))
		val empty = teacher.group("Prep 3 B", teacher.weekly("16:00"))
		val whole = teacher.call("GET", "seasons/${teacher.season}").expect(200).body!!
		assertEquals(listOf("1", "67"), whole["progress"].text("sessionCount", "attendancePercent"))
		val none = whole["groupProgress"].values().single { it["groupId"].uuid() == empty }["progress"]
		assertTrue(none["sessionCount"].asInt() == 0 && none["attendancePercent"].isNull)
	}

	@Test
	fun `sessions at a home count too`() {
		val teacher = Teacher()
		val omar = teacher.child("Omar")
		val home = teacher.group("Home", teacher.weekly("10:00"), place = "STUDENT_HOME")
		teacher.assign(home, omar)
		val id = teacher.started(home, "10:00")
		teacher.mark(id, omar to "PRESENT").expect(200)
		teacher.end(id).expect(200)
		assertEquals(listOf("1", "1"), teacher.call("GET", "groups/$home").expect(200).body!!["studentProgress"][0].text("attendedCount", "sessionCount"))
		for ((path, token) in listOf("me/children/${omar.id}/attendance" to omar.parent.token, "me/teacher/students/${omar.id}/attendance" to teacher.me.token)) {
			val seen = api.call("GET", "/api/$path", token = token).expect(200).body!!
			assertEquals(listOf("1", "1"), listOf(seen["presentCount"], seen["sessions"]["totalItems"]).map { it.asString() })
		}
	}

	@Test
	fun `another teacher finds nothing, and admins and the center only look`() {
		val teacher = Teacher()
		val omar = teacher.child("Omar")
		val here = teacher.group("Here", teacher.weekly("10:00"))
		val home = teacher.group("Home", teacher.weekly("12:00"), place = "STUDENT_HOME")
		teacher.assign(here, omar)
		val id = teacher.started(here, "10:00")
		teacher.mark(id, omar to "LATE").expect(200)
		teacher.end(id).expect(200)
		val elsewhere = teacher.started(home, "12:00")

		val other = Teacher()
		for (reply in listOf(other.call("GET", "sessions/$id"), other.mark(id, omar to "ABSENT"), other.end(id), other.call("DELETE", "sessions/$id"))) {
			reply.expect(404, "SESSION_NOT_FOUND")
		}
		other.start(here, "10:00").expect(404, "GROUP_NOT_FOUND")
		assertEquals(0, other.list().size)
		assertEquals(0, other.call("GET", "students/${omar.id}/attendance").expect(200).body!!["sessions"]["totalItems"].asInt())

		fun get(path: String, token: String) = api.call("GET", "/api/$path", token = token)
		fun ids(reply: Reply) = reply.expect(200).body!!["items"].values().map { it["id"].uuid() }
		val admin = person("ADMIN").token
		assertEquals(listOf(elsewhere, id), ids(get("users/${teacher.me.id}/sessions", admin)))
		assertEquals(teacher.call("GET", "sessions/$id").body, get("users/${teacher.me.id}/sessions/$id", admin).expect(200).body)
		get("users/${other.me.id}/sessions/$id", admin).expect(404, "SESSION_NOT_FOUND")
		get("users/${teacher.me.id}/sessions", omar.parent.token).expect(403)
		get("me/teacher/sessions", omar.parent.token).expect(403)
		api.call("POST", "/api/me/teacher/groups/$here/sessions", mapOf("startTime" to "10:00"), admin).expect(403)

		val email = Unique.email()
		api.createCenterAccount(teacher.center, email, root).expect(201)
		val desk = signIn(email)
		val center = "me/center/teachers/${teacher.me.id}/sessions"
		assertEquals(listOf(id), ids(get(center, desk)))

		val all = "users/${teacher.me.id}/sessions"
		val day = api.call("GET", "/api/$all/$id", token = admin).expect(200).body!!["session"]["date"].asString().let(LocalDate::parse)
		assertEquals(listOf(id), ids(get("$all?search=HER", admin)))
		assertEquals(listOf(elsewhere), ids(get("$all?search=home&status=RUNNING", admin)))
		assertEquals(listOf(elsewhere, id), ids(get("$all?grade=PREP_3&from=$day&to=$day", admin)))
		for (none in listOf("search=%25", "grade=SEC_1", "from=${day.plusDays(1)}", "to=${day.minusDays(1)}")) {
			assertEquals(emptyList(), ids(get("$all?$none", admin)))
			assertEquals(emptyList(), ids(get("$center?$none", desk)))
		}
		// The center cannot find what meets elsewhere.
		assertEquals(emptyList(), ids(get("$center?search=home", desk)))
		assertEquals(listOf("1", "0", "1", "0"), counts(get("$center/$id", desk).expect(200).body!!["session"]))
		get("$center/$elsewhere", desk).expect(404, "SESSION_NOT_FOUND")
		assertEquals("1", get("me/center/students/CHILD/${omar.id}/attendance", desk).expect(200).body!!["lateCount"].asString())
		get("me/center/teachers/${other.me.id}/sessions", desk).expect(404, "USER_NOT_FOUND")
	}

	@Test
	fun `a teacher under review cannot start a session`() {
		val teacher = Teacher()
		val group = teacher.group("Prep 3 A", teacher.weekly("10:00"))
		db.update("update users set status = 'PENDING_APPROVAL' where id = ?", "${teacher.me.id}")
		teacher.start(group, "10:00").expect(409, "TEACHER_NOT_ACTIVE")
		assertFalse(teacher.today().isEmpty())
	}
}
