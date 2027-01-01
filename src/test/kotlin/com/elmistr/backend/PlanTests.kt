package com.elmistr.backend

import com.elmistr.backend.entities.Season
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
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
class PlanTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	private val api by lazy { ApiClient(mvc, json) }
	private val root by lazy { api.root() }
	private val today = Season.today()
	private val seasonEnd = today.plusDays(100)

	/** Small limits, so that the tests need few students. */
	@BeforeEach
	fun setUp() {
		limits("FREE" to 2, "START" to 3, "PLUS" to 4)
		limitsOn(true)
	}

	/** The other tests know nothing about plans. */
	@AfterEach
	fun tearDown() {
		limitsOn(false)
		limits("FREE" to 20, "START" to 60, "PLUS" to 150)
	}

	private fun limits(vararg limits: Pair<String, Int>) = limits.forEach { (code, students) -> db.update("update plans set max_students = ? where code = ?", students, code) }
	private fun limitsOn(on: Boolean) = api.call("PUT", "/api/plans/limits", mapOf("active" to on), root).expect(200)

	/** A teacher with a season of now. */
	private inner class Teacher {
		val id: UUID
		val token: String
		val season: UUID
		private var nextHour = 8

		init {
			val email = Unique.email()
			id = api.createUser("TEACHER", email, Unique.phone(), token = root).expect(201).userId
			token = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
			api.call("PATCH", "/api/me/teacher/profile", mapOf("grades" to listOf("PREP_3")), token).expect(200)
			val price = mapOf("grade" to "PREP_3", "place" to "STUDENT_HOME", "oneSession" to 100, "severalSessions" to 100, "term" to 100, "fullYear" to 100)
			val places = mapOf("places" to listOf(mapOf("place" to "STUDENT_HOME", "maxDistanceKm" to 5)), "prices" to listOf(price))
			api.call("PUT", "/api/me/teacher/places-and-prices", places, token).expect(200)
			season = season(today.minusDays(30), seasonEnd)
		}

		fun call(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/teacher/$path", body, token)
		fun season(from: LocalDate, to: LocalDate) = call("POST", "seasons", mapOf("startDate" to "$from", "endDate" to "$to")).expect(201).body!!["id"].uuid()
		fun group(name: String): UUID {
			val slot = mapOf("day" to today.dayOfWeek.name, "startTime" to "%02d:00".format(nextHour++), "minutes" to 60)
			val body = mapOf("name" to name, "grade" to "PREP_3", "place" to "STUDENT_HOME", "seats" to 12, "slotIds" to api.slotIds(season, listOf(slot), token))
			return call("POST", "seasons/$season/groups", body).expect(201).body!!["id"].uuid()
		}
		fun children(count: Int): List<UUID> {
			val email = Unique.email()
			api.createUser("USER", email, token = root).expect(201)
			val parent = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
			return List(count) {
				val body = mapOf("firstName" to "Child$it", "lastName" to "Hassan", "grade" to "PREP_3", "schoolType" to "ARABIC")
				val child = api.call("POST", "/api/me/children", body, parent).expect(201).body!!["id"].uuid()
				child.also { _ -> api.call("PUT", "/api/children/$child/teachers/$id", token = root).expect(200) }
			}
		}
		fun assign(group: UUID, children: List<UUID>) = call("PUT", "groups/$group/students", mapOf("students" to children.map { mapOf("kind" to "CHILD", "id" to it) }))
		fun plan() = call("GET", "plan").expect(200).body!!
		fun given(plan: String, period: String = "MONTH") = api.call("POST", "/api/users/$id/plan", mapOf("plan" to plan, "period" to period), root)
		fun end() = api.call("DELETE", "/api/users/$id/plan", token = root).expect(200).body!!["current"]
		fun paysFor(group: UUID, child: UUID, length: String, paid: Boolean = true) =
			call("PATCH", "groups/$group/students/CHILD/$child", mapOf("paysFor" to length, "paidInCash" to paid))
		fun keep(vararg groups: UUID) = call("PUT", "plan/groups", mapOf("groupIds" to groups))
		fun start(group: UUID, hour: Int) = call("POST", "groups/$group/sessions", mapOf("startTime" to "%02d:00".format(hour)))
		fun statuses() = plan()["groups"].values().associate { it["name"].asString() to it["status"].asString() }

		/** As if the last plan ended [days] ago. */
		fun endedAgo(days: Long) = db.update("update teacher_plans set start_date = ?, end_date = ?, stopped_at = null where teacher_id = ?", today.minusDays(days + 30), today.minusDays(days), "$id")
	}

	private fun JsonNode.text(vararg fields: String) = fields.map { this[it].asString() }
	private val JsonNode.code get() = this["plan"]["code"].asString()

	@Test
	fun `a full plan takes no more students and names the next one`() {
		val teacher = Teacher()
		val (a, b) = listOf("A", "B").map(teacher::group)
		val (one, two, three) = teacher.children(3)
		teacher.assign(a, listOf(one)).expect(200)
		teacher.assign(b, listOf(two)).expect(200)
		assertEquals(listOf("2", "0", "true", "false"), teacher.plan().text("studentCount", "studentsLeft", "limitsOn", "mustChooseGroups"))
		val refused = teacher.assign(b, listOf(two, three)).expect(409, "PLAN_FULL")
		listOf("Free", "2 students", "Start", "149", "1,190").forEach { assertContains(refused.body!!["message"].asString(), it) }
		val body = mapOf("firstName" to "New", "lastName" to "Child", "parentPhone" to Unique.phone(), "paysFor" to "ONE_SESSION")
		teacher.call("POST", "groups/$a/students", body).expect(409, "PLAN_FULL")
		// Moving, swapping and taking out still work.
		teacher.assign(b, listOf(two, one)).expect(200)
		teacher.assign(b, listOf(two, three)).expect(200)
		teacher.assign(b, listOf(two)).expect(200)
		teacher.assign(b, listOf(two, three)).expect(200)
		assertEquals("2", teacher.plan()["studentCount"].asString())
		// Not even an admin goes over it.
		val group = "/api/users/${teacher.id}/groups/$a/students"
		assertEquals("PLAN_FULL", api.call("PUT", group, mapOf("students" to listOf(mapOf("kind" to "CHILD", "id" to one))), root).code)

		teacher.given("START").expect(201)
		teacher.assign(a, listOf(one)).expect(200)
		assertEquals(listOf("3", "0"), teacher.plan().text("studentCount", "studentsLeft"))
		// Without the limits there is room for everyone.
		limitsOn(false)
		teacher.assign(a, listOf(one) + teacher.children(2)).expect(200)
	}

	@Test
	fun `two requests at once cannot go over the limit`() {
		val teacher = Teacher()
		val groups = listOf("A", "B").map(teacher::group)
		val (one, two, three) = teacher.children(3)
		teacher.assign(groups[0], listOf(one)).expect(200)
		val pool = Executors.newFixedThreadPool(2)
		val answers = pool.invokeAll(listOf(Callable { teacher.assign(groups[0], listOf(one, two)).status }, Callable { teacher.assign(groups[1], listOf(three)).status })).map { it.get() }
		pool.shutdown()
		assertEquals(listOf(200, 409), answers.sorted())
		assertEquals("2", teacher.plan()["studentCount"].asString())
	}

	@Test
	fun `after a plan ends there are seven days in which only adding is refused`() {
		val teacher = Teacher()
		teacher.given("START").expect(201)
		val (a, b) = listOf("A", "B").map(teacher::group)
		val children = teacher.children(4)
		teacher.assign(a, children.take(2)).expect(200)
		teacher.assign(b, children.slice(2..2)).expect(200)
		teacher.keep(a).expect(409, "PLAN_NOTHING_TO_CHOOSE")

		val stopped = teacher.end()
		assertEquals(listOf("FREE", "3", "0", "false", "true", "true"), listOf(stopped.code) + stopped.text("studentCount", "studentsLeft", "mustChooseGroups", "canChooseGroups", "canOpenOldSeasons"))
		assertEquals(listOf("START", "MONTH", "$today", "${today.plusDays(7)}"), stopped["ended"].text("plan", "period", "endDate", "renewUntil"))
		// The same as when it ends by itself, up to the last day.
		teacher.endedAgo(7)
		assertEquals("$today", teacher.plan()["ended"]["renewUntil"].asString())
		assertEquals(mapOf("A" to "OPEN", "B" to "OPEN"), teacher.statuses())
		teacher.assign(b, children.slice(2..3)).expect(409, "PLAN_FULL")
		teacher.assign(b, listOf(children[1], children[2])).expect(200)
		teacher.assign(a, children.take(2)).expect(200)
		teacher.paysFor(b, children[2], "ONE_SESSION", paid = false).expect(200)

		// The choice can be changed, and only counts after these days.
		teacher.keep(a, b).expect(409, "PLAN_TOO_MANY_KEPT")
		teacher.keep(b).expect(200)
		val kept = teacher.keep(a).expect(200).body!!
		assertEquals(listOf("true", "false"), kept["groups"].values().map { it["kept"].asString() })
		assertEquals(mapOf("A" to "OPEN", "B" to "OPEN"), teacher.statuses())
		teacher.start(b, 9).expect(201)

		teacher.endedAgo(8)
		val over = teacher.plan()
		assertTrue(over["ended"].isNull)
		assertEquals(listOf("2", "false", "false", "false"), over.text("studentCount", "mustChooseGroups", "canChooseGroups", "canOpenOldSeasons"))
		assertEquals(mapOf("A" to "OPEN", "B" to "READ_ONLY"), teacher.statuses())
	}

	@Test
	fun `after those days the teacher chooses the groups to keep`() {
		val teacher = Teacher()
		teacher.given("START").expect(201)
		val (a, b) = listOf("A", "B").map(teacher::group)
		val children = teacher.children(4)
		teacher.assign(a, children.take(2)).expect(200)
		teacher.assign(b, children.slice(2..2)).expect(200)
		teacher.endedAgo(8)

		assertTrue(teacher.plan()["mustChooseGroups"].asBoolean())
		assertEquals(mapOf("A" to "READ_ONLY", "B" to "READ_ONLY"), teacher.statuses())
		teacher.assign(a, children.take(1)).expect(409, "PLAN_CHOOSE_GROUPS")
		teacher.start(a, 8).expect(409, "PLAN_CHOOSE_GROUPS")
		teacher.call("GET", "groups/$a").expect(200)

		teacher.keep(a, b).expect(409, "PLAN_TOO_MANY_KEPT")
		teacher.keep(UNKNOWN).expect(404, "GROUP_NOT_FOUND")
		val kept = teacher.keep(a).expect(200).body!!
		assertEquals(listOf("2", "0", "false"), kept.text("studentCount", "studentsLeft", "mustChooseGroups"))
		assertEquals(mapOf("A" to "OPEN", "B" to "READ_ONLY"), teacher.statuses())
		teacher.keep(b).expect(409, "PLAN_NOTHING_TO_CHOOSE")
		teacher.assign(b, emptyList()).expect(409, "PLAN_GROUP_LOCKED")
		teacher.assign(a, children.take(2) + children[2]).expect(409, "PLAN_GROUP_LOCKED")
		teacher.assign(a, children.take(2) + children[3]).expect(409, "PLAN_FULL")
		teacher.start(a, 8).expect(201)

		// A plan opens them all again.
		teacher.given("START").expect(201)
		assertEquals(setOf("OPEN"), teacher.statuses().values.toSet())
		teacher.assign(b, children.slice(2..2)).expect(200)
	}

	@Test
	fun `a group that is not kept finishes its paid sessions`() {
		val teacher = Teacher()
		teacher.given("START").expect(201)
		val (a, b) = listOf("A", "B").map(teacher::group)
		val children = teacher.children(3)
		teacher.assign(a, children.take(2)).expect(200)
		teacher.assign(b, children.takeLast(1)).expect(200)
		fun paidUntil(): String? = teacher.plan()["groups"].values().single { it["name"].asString() == "B" }["paidUntil"].takeIf { !it.isNull }?.asString()
		// The group meets once a week from today, and the season ends in 100 days.
		val lastLesson = today.plusWeeks(14)
		for ((length, until) in listOf("ONE_SESSION" to today, "SEVERAL_SESSIONS" to lastLesson, "FULL_YEAR" to seasonEnd, "TERM" to seasonEnd)) {
			teacher.paysFor(b, children[2], length).expect(200)
			assertEquals("$until", paidUntil(), length)
		}
		// Saying the same again is not a new payment.
		db.update("update group_students set paid_until = ? where group_id = ?", today, "$b")
		teacher.paysFor(b, children[2], "TERM").expect(200)
		assertEquals("$today", paidUntil())

		teacher.endedAgo(8)
		assertEquals(mapOf("A" to "READ_ONLY", "B" to "FINISHING"), teacher.statuses())
		teacher.keep(a).expect(200)
		assertEquals(mapOf("A" to "OPEN", "B" to "FINISHING"), teacher.statuses())
		// Only its sessions go on: no new students or payments.
		teacher.assign(b, emptyList()).expect(409, "PLAN_GROUP_LOCKED")
		teacher.paysFor(b, children[2], "FULL_YEAR").expect(409, "PLAN_GROUP_LOCKED")
		val session = teacher.start(b, 9).expect(201).body!!["session"]["id"].asString()
		val present = mapOf("students" to listOf(mapOf("kind" to "CHILD", "id" to children[2], "attendance" to "PRESENT")))
		teacher.call("PUT", "sessions/$session/attendance", present).expect(200)
		teacher.call("POST", "sessions/$session/end").expect(200)
		teacher.call("PUT", "sessions/$session/attendance", present).expect(200)

		db.update("update group_students set paid_until = ? where group_id = ?", today.minusDays(1), "$b")
		assertEquals("READ_ONLY", teacher.statuses()["B"])
		teacher.call("PUT", "sessions/$session/attendance", present).expect(409, "PLAN_GROUP_LOCKED")
	}

	@Test
	fun `the free plan lists old seasons but does not open them`() {
		val teacher = Teacher()
		val group = teacher.group("A")
		db.update("update seasons set end_date = ? where id = ?", today.minusDays(1), "${teacher.season}")
		assertEquals(1, teacher.call("GET", "seasons").expect(200).body!!.let { it["items"] ?: it }.size())
		for (path in listOf("seasons/${teacher.season}", "seasons/${teacher.season}/slots", "groups/$group")) teacher.call("GET", path).expect(409, "PLAN_NEEDED")
		api.call("GET", "/api/users/${teacher.id}/seasons/${teacher.season}", token = root).expect(200)
		fun listed() = listOf("groups", "groups/seasons").map { teacher.call("GET", it).expect(200).body!!["totalItems"].asInt() }
		assertEquals(listOf(0, 0), listed())
		teacher.given("START").expect(201)
		assertEquals(listOf(1, 1), listed())
		for (path in listOf("seasons/${teacher.season}", "groups/$group")) teacher.call("GET", path).expect(200)
		teacher.endedAgo(7)
		teacher.call("GET", "groups/$group").expect(200)
		teacher.endedAgo(8)
		teacher.call("GET", "groups/$group").expect(409, "PLAN_NEEDED")
	}

	@Test
	fun `plans last a month or a season, and grow when given again`() {
		val teacher = Teacher()
		fun end(reply: Reply) = reply.expect(201).body!!["current"]["endDate"].asString()
		val month = today.plusMonths(1).minusDays(1)
		assertEquals("$month", end(teacher.given("START")))
		assertEquals("${month.plusDays(1).plusMonths(1).minusDays(1)}", end(teacher.given("START")))
		assertEquals("$seasonEnd", end(teacher.given("PLUS", "SEASON")))
		assertEquals("$seasonEnd", end(teacher.given("PRO", "SEASON")))
		teacher.given("PRO", "SEASON").expect(409, "PLAN_NEEDS_SEASON")
		teacher.season(seasonEnd.plusDays(10), seasonEnd.plusDays(200))
		assertEquals("${seasonEnd.plusDays(200)}", end(teacher.given("PRO", "SEASON")))
		teacher.given("FREE").expect(400)
		val history = api.call("GET", "/api/users/${teacher.id}/plan", token = root).expect(200).body!!["history"].values().toList()
		assertEquals(listOf("PRO", "PRO", "PLUS", "START", "START"), history.map { it["plan"].asString() })
		assertEquals(4, history.count { !it["stoppedAt"].isNull })
		// It ends by itself.
		db.update("update teacher_plans set end_date = ? where teacher_id = ?", today.minusDays(1), "${teacher.id}")
		assertEquals("FREE", teacher.plan().code)
		// Moving to a bigger plan costs only the difference.
		teacher.given("START", "SEASON").expect(201)
		val choices = teacher.call("GET", "plans").expect(200).body!!.values().associateBy { it["code"].asString() }
		assertEquals(listOf("800", "249", "true"), choices.getValue("PLUS").text("seasonDue", "monthlyDue", "bigger"))
	}

	@Test
	fun `an admin renews a plan that ended for cash`() {
		val teacher = Teacher()
		val path = "/api/users/${teacher.id}/plan"
		fun details() = api.call("GET", path, token = root).expect(200).body!!
		fun renew() = api.call("POST", "$path/renewal", token = root)
		renew().expect(409, "PLAN_NOTHING_TO_RENEW")
		teacher.given("START").expect(201)
		renew().expect(409, "PLAN_NOT_ENDED")
		assertTrue(details()["renewal"].isNull)

		// Also after the days to renew, and for the price of now.
		teacher.endedAgo(30)
		val month = today.plusMonths(1).minusDays(1)
		assertEquals(listOf("START", "MONTH", "149", "$month"), details()["renewal"].text("plan", "period", "price", "endDate"))
		api.call("POST", "$path/renewal", token = teacher.token).expect(403)
		// Two clicks count the money once.
		val pool = Executors.newFixedThreadPool(2)
		val statuses = try {
			pool.invokeAll(List(2) { Callable { renew().status } }).map { it.get() }.sorted()
		} finally {
			pool.shutdown()
		}
		assertEquals(listOf(201, 409), statuses)
		assertEquals("START", teacher.plan().code)
		val (renewed, old) = details()["history"].values().toList()
		assertEquals(listOf("$today", "$month"), renewed.text("startDate", "endDate"))
		assertEquals(149, renewed["cash"]["amount"].asInt())
		assertEquals(api.call("GET", "/api/me", token = root).expect(200).body!!["id"].asString(), renewed["givenBy"]["id"].asString())
		assertTrue(old["cash"].isNull)
		assertTrue(old["stoppedAt"].isNull)
		val receipt = teacher.call("GET", "plan/payments").expect(200).body!!["items"].values().single()
		assertEquals(listOf(149, true, true), listOf(receipt["amount"].asInt(), receipt["store"].isNull, receipt["orderId"].isNull))

		// A season needs a season.
		teacher.end()
		teacher.given("PLUS", "SEASON").expect(201)
		teacher.end()
		assertEquals("$seasonEnd", details()["renewal"]["endDate"].asString())
		db.update("update seasons set start_date = ?, end_date = ? where id = ?", today.minusDays(60), today.minusDays(1), "${teacher.season}")
		assertTrue(details()["renewal"]["endDate"].isNull)
		renew().expect(409, "PLAN_NEEDS_SEASON")
	}

	@Test
	fun `admins change plans within the rules`() {
		fun change(code: String, students: Int?, month: Int = 100, season: Int = 900) =
			api.call("PUT", "/api/plans/$code", mapOf("maxStudents" to students, "monthlyPrice" to month, "seasonPrice" to season), root)
		change("START", 4).expect(400, "INVALID_PLAN_LIMIT")
		change("START", null).expect(400)
		change("MAX", 500).expect(400)
		change("FREE", 2).expect(400)
		assertEquals("4", db.queryForObject("select max_students from plans where code = 'PLUS'", String::class.java))
		change("START", 3, 149, 1190).expect(200)
	}
}
