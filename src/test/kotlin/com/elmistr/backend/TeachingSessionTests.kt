package com.elmistr.backend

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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@Import(FakeSenderConfig::class)
@ActiveProfiles("test")
class TeachingSessionTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var sender: FakeSender
	@Autowired lateinit var db: JdbcTemplate
	private val api by lazy { ApiClient(mvc, json) }
	private val root by lazy { api.root() }
	private val start = LocalDate.now().minusDays(30)
	private val end = LocalDate.now().plusDays(200)

	@BeforeEach
	fun reset() {
		sender.clear()
		sender.isAvailable = true
		sender.canInvite = true
	}

	private class Person(val id: UUID, val token: String)

	private fun signIn(role: String): Person {
		val email = Unique.email()
		val id = api.createUser(role, email, token = root).expect(201).userId
		return Person(id, api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access)
	}

	/** Teaches PREP_2 and PREP_3, at one center and at students' homes, for 180 and 260. */
	private fun teacher(): Person = signIn("TEACHER").also { teacher ->
		api.call("PATCH", "/api/me/teacher/profile", mapOf("grades" to listOf("PREP_2", "PREP_3")), teacher.token).expect(200)
		fun price(place: String, one: Int) =
			mapOf("grade" to "PREP_3", "place" to place, "oneSession" to one, "severalSessions" to one - 10, "term" to one - 30, "fullYear" to one - 45)
		val places = listOf(mapOf("place" to "CENTER", "centerIds" to listOf(api.createCenter("El Nour", root))), mapOf("place" to "STUDENT_HOME", "maxDistanceKm" to 5))
		api.call("PUT", "/api/me/teacher/places-and-prices", mapOf("places" to places, "prices" to listOf(price("CENTER", 180), price("STUDENT_HOME", 260))), teacher.token).expect(200)
	}

	private fun Person.call(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/teacher/$path", body, token)
	private fun Person.newSession(from: Any = start, to: Any = end) = call("POST", "sessions", mapOf("startDate" to "$from", "endDate" to "$to"))
	private fun Person.session() = newSession().expect(201).body!!["id"].uuid()
	private fun weekly(day: String, time: String = "17:00", minutes: Int = 90) = mapOf("day" to day, "startTime" to time, "minutes" to minutes)
	private fun Person.newGroup(session: UUID, name: String, vararg slots: Map<String, Any>, extra: Map<String, Any?> = emptyMap()) =
		call("POST", "sessions/$session/groups", mapOf("name" to name, "grade" to "PREP_3", "place" to "CENTER", "seats" to 12, "slots" to slots.toList()) + extra)
	private fun Person.group(session: UUID, name: String, vararg slots: Map<String, Any>, seats: Int = 12) =
		newGroup(session, name, *slots, extra = mapOf("seats" to seats)).expect(201).body!!["id"].uuid()

	/** A child of a new user, who learns with this teacher. */
	private fun Person.child(firstName: String, grade: String = "PREP_3"): UUID {
		val user = signIn("USER")
		val id = api.call("POST", "/api/me/children", mapOf("firstName" to firstName, "lastName" to "Hassan", "grade" to grade, "schoolType" to "ARABIC"), user.token)
			.expect(201).body!!["id"].uuid()
		api.call("PUT", "/api/children/$id/teachers/${this.id}", token = root).expect(200)
		return id
	}
	private fun Person.assign(group: UUID, vararg children: UUID) =
		call("PUT", "groups/$group/students", mapOf("students" to children.map { mapOf("kind" to "CHILD", "id" to it) }))
	private fun Person.inGroup(group: UUID) = call("GET", "groups/$group").expect(200).body!!["students"].values().map { it["id"].uuid() }
	private fun Person.newStudent(group: UUID, phone: String, first: String = "Yara", last: String = "Hisham", extra: Map<String, Any> = emptyMap()) =
		call("POST", "groups/$group/students", mapOf("firstName" to first, "lastName" to last, "parentPhone" to phone, "paysFor" to "ONE_SESSION") + extra)
	private fun endSession(id: UUID) = db.update("update teaching_sessions set start_date = '2020-09-01', end_date = '2021-06-30' where id = ?", "$id")
	private fun register(kind: String, phone: String, vararg extra: Pair<String, Any>): Reply {
		api.call("POST", "/api/auth/codes", mapOf("phone" to phone, "purpose" to "SIGN_UP")).expect(202)
		return api.call("POST", "/api/auth/register/$kind", mapOf(
			"firstName" to "Mona", "lastName" to "Ibrahim", "phone" to phone, "code" to sender.next().code, "password" to ApiClient.PASSWORD, "acceptTerms" to true,
		) + extra)
	}

	@Test
	fun `a teacher creates sessions that do not overlap`() {
		val teacher = teacher()
		teacher.newSession(end, start).expect(400, "INVALID_SESSION_DATES")
		teacher.newSession(start, start).expect(400, "INVALID_SESSION_DATES")
		teacher.newSession("2020-09-01", "2021-06-30").expect(400, "SESSION_IN_PAST")
		val session = teacher.newSession().expect(201).body!!
		val id = session["id"].uuid()
		assertEquals(listOf("$start", "$end", "OPEN", "0", "0"), listOf("startDate", "endDate", "status", "groupCount", "studentCount").map { session[it].asString() })

		teacher.newSession(end, end.plusDays(10)).expect(409, "SESSION_OVERLAP")
		val next = teacher.newSession(end.plusDays(1), end.plusDays(300)).expect(201).body!!["id"].uuid()
		assertEquals(listOf(next, id), teacher.call("GET", "sessions").expect(200).body!!.values().map { it["id"].uuid() })
		teacher.call("PATCH", "sessions/$id", mapOf("endDate" to "${end.plusDays(1)}")).expect(409, "SESSION_OVERLAP")
		assertEquals("${end.minusDays(1)}", teacher.call("PATCH", "sessions/$id", mapOf("endDate" to "${end.minusDays(1)}")).expect(200).body!!["endDate"].asString())
		// Another teacher can use the same dates.
		teacher().newSession().expect(201)

		teacher.group(id, "Prep 3 A", weekly("SATURDAY"))
		teacher.call("DELETE", "sessions/$id").expect(409, "SESSION_HAS_GROUPS")
		teacher.call("DELETE", "sessions/$next").expect(200)
	}

	@Test
	fun `a group has a grade, a place, seats, slots and a price`() {
		val teacher = teacher()
		val session = teacher.session()
		val once = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY))
		val group = teacher.newGroup(session, " Prep 3 B ", weekly("WEDNESDAY"), weekly("SATURDAY", "19:05", 60), mapOf("date" to "$once", "startTime" to "17:00", "minutes" to 120))
			.expect(201).body!!
		assertEquals(listOf("Prep 3 B", "PREP_3", "CENTER", "12", "0"), listOf("name", "grade", "place", "seats", "studentCount").map { group[it].asString() })
		assertEquals("El Nour", group["center"]["name"].asString())
		assertEquals(180, group["price"]["oneSession"].asInt())
		assertEquals(
			listOf("SATURDAY 19:05 60 null", "MONDAY 17:00 120 $once", "WEDNESDAY 17:00 90 null"),
			group["slots"].values().map { slot -> "${slot["day"].asString()} ${slot["startTime"].asString()} ${slot["minutes"].asInt()} ${slot["date"].takeUnless { it.isNull }?.asString()}" },
		)
		val id = group["id"].uuid()
		assertEquals(group, teacher.call("GET", "groups/$id").expect(200).body!!["group"])

		fun refused(code: String, vararg extra: Pair<String, Any?>, slot: Map<String, Any> = weekly("FRIDAY")) =
			teacher.newGroup(session, "Refused", slot, extra = extra.toMap()).expect(400, code)
		refused("GRADE_NOT_TAUGHT", "grade" to "SEC_3")
		refused("PLACE_NOT_TAUGHT", "place" to "TEACHER_HOME")
		refused("INVALID_CENTER", "centerId" to api.createCenter("Elsewhere", root))
		refused("VALIDATION_FAILED", "name" to " ")
		refused("VALIDATION_FAILED", "seats" to 0)
		refused("VALIDATION_FAILED", "slots" to emptyList<Any>())
		refused("INVALID_SLOT", slot = weekly("FRIDAY", "23:00", 90))
		refused("INVALID_SLOT", slot = mapOf("startTime" to "17:00", "minutes" to 60))
		refused("INVALID_SLOT", slot = weekly("FRIDAY") + ("date" to "$once"))
		refused("INVALID_SLOT", slot = mapOf("date" to "${end.plusDays(1)}", "startTime" to "17:00", "minutes" to 60))
		teacher.newGroup(session, "Until midnight", weekly("FRIDAY", "22:30", 90)).expect(201)
		assertEquals(2, teacher.call("GET", "sessions/$session").expect(200).body!!["groups"].size())

		val changed = teacher.call("PATCH", "groups/$id", mapOf("place" to "STUDENT_HOME", "seats" to 1, "slots" to listOf(weekly("WEDNESDAY"), weekly("THURSDAY")))).expect(200).body!!
		assertEquals(listOf("Prep 3 B", "STUDENT_HOME", "1", "260"), listOf(changed["name"], changed["place"], changed["seats"], changed["price"]["oneSession"]).map { it.asString() })
		assertTrue(changed["center"].isNull)
		assertEquals(listOf("WEDNESDAY", "THURSDAY"), teacher.call("GET", "groups/$id").body!!["group"]["slots"].values().map { it["day"].asString() })
		assertEquals("El Nour", teacher.call("PATCH", "groups/$id", mapOf("place" to "CENTER")).expect(200).body!!["center"]["name"].asString())
		assertTrue(teacher.call("PATCH", "groups/$id", mapOf("grade" to "PREP_2")).expect(200).body!!["price"].isNull)
		teacher.call("DELETE", "groups/$id").expect(200)
		teacher.call("GET", "groups/$id").expect(404, "GROUP_NOT_FOUND")
	}

	@Test
	fun `each group needs its own slot`() {
		val teacher = teacher()
		val session = teacher.session()
		teacher.group(session, "Prep 3 A", weekly("SATURDAY"))
		val other = teacher.group(session, "Prep 3 B", weekly("SUNDAY"))
		val taken = teacher.newGroup(session, "Late", weekly("SATURDAY", "18:29", 60)).expect(409, "SLOT_TAKEN")
		assertEquals("Prep 3 A already has a lesson at this time. Each group needs its own slot", taken.body!!["message"].asString())
		teacher.call("PATCH", "groups/$other", mapOf("slots" to listOf(weekly("SATURDAY", "16:00", 61)))).expect(409, "SLOT_TAKEN")
		assertEquals("SUNDAY", teacher.call("GET", "groups/$other").body!!["group"]["slots"][0]["day"].asString())
		teacher.newGroup(session, "Itself", weekly("MONDAY"), weekly("MONDAY", "18:00")).expect(409, "SLOT_TAKEN")

		// A single lesson is in the way of a weekly one on that day, but not of another date.
		val saturday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
		fun on(date: LocalDate, time: String) = mapOf("date" to "$date", "startTime" to time, "minutes" to 60)
		teacher.newGroup(session, "Once", on(saturday, "17:30")).expect(409, "SLOT_TAKEN")
		teacher.group(session, "Once", on(saturday, "18:30"))
		teacher.group(session, "Once later", on(saturday.plusWeeks(1), "18:30"))
		teacher.newGroup(session, "Weekly", weekly("SATURDAY", "19:00")).expect(409, "SLOT_TAKEN")
		// Dates that would leave a single lesson outside the session.
		teacher.call("PATCH", "sessions/$session", mapOf("endDate" to "${saturday.plusDays(1)}")).expect(400, "INVALID_SLOT")
		// Keeping its own slot is not a clash.
		teacher.call("PATCH", "groups/$other", mapOf("slots" to listOf(weekly("SUNDAY"), weekly("TUESDAY")))).expect(200)
	}

	@Test
	fun `a teacher assigns their own students and moves them between groups`() {
		val teacher = teacher()
		val session = teacher.session()
		val a = teacher.group(session, "Prep 3 A", weekly("SATURDAY"), seats = 2)
		val b = teacher.group(session, "Prep 3 B", weekly("SUNDAY"))
		val (adam, farida, hana) = listOf("Adam", "Farida", "Hana").map { teacher.child(it) }
		val younger = teacher.child("Younger", "PREP_2")
		val user = signIn("USER")
		api.call("PUT", "/api/users/${user.id}/teachers/${teacher.id}", token = root).expect(200)

		val saved = teacher.assign(a, farida, adam, adam).expect(200).body!!
		assertEquals(listOf(adam, farida), saved["students"].values().map { it["id"].uuid() })
		assertEquals(listOf(2, 180), listOf(saved["group"]["studentCount"].asInt(), saved["students"][0]["pricePerSession"].asInt()))
		teacher.assign(a, adam, farida, hana).expect(409, "GROUP_FULL")
		teacher.assign(a, younger).expect(409, "STUDENT_OTHER_GRADE")
		teacher.assign(a, teacher().child("Stranger")).expect(404, "NOT_YOUR_STUDENT")
		teacher.assign(a, UNKNOWN).expect(404, "NOT_YOUR_STUDENT")
		assertEquals(listOf(adam, farida), teacher.inGroup(a))
		teacher.call("PATCH", "groups/$a", mapOf("seats" to 1)).expect(409, "GROUP_FULL")
		teacher.call("PATCH", "groups/$a", mapOf("grade" to "PREP_2")).expect(409, "STUDENT_OTHER_GRADE")
		teacher.call("DELETE", "groups/$a").expect(409, "GROUP_HAS_STUDENTS")

		val paid = teacher.call("PATCH", "groups/$a/students/CHILD/$adam", mapOf("paysFor" to "TERM", "paidInCash" to true)).expect(200).body!!
		assertEquals(150, paid["pricePerSession"].asInt())
		val moved = teacher.assign(b, adam).expect(200).body!!["students"][0]
		assertEquals("TERM" to true, moved["paysFor"].asString() to moved["paidInCash"].asBoolean())
		assertEquals(listOf(farida), teacher.inGroup(a))

		fun students(query: String): List<Pair<String, String?>> = teacher.call("GET", "sessions/$session/students?$query").expect(200).body!!["items"].values()
			.map { it["fullName"].asString() to it["group"].takeUnless(JsonNode::isNull)?.get("name")?.asString() }
		val prep3 = listOf("Adam Hassan" to "Prep 3 B", "Farida Hassan" to "Prep 3 A", "Hana Hassan" to null, "Test User" to null)
		assertEquals(prep3, students("grade=PREP_3"))
		assertEquals(prep3.take(2), students("inGroup=true"))
		assertEquals(listOf("Hana Hassan" to null), students("inGroup=false&search=hana"))
		assertEquals(5, students("").size)
		assertEquals(listOf("Farida Hassan" to "Prep 3 A"), students("page=1&size=1"))
		assertEquals(2, teacher.call("GET", "sessions").body!![0]["studentCount"].asInt())

		teacher.call("PUT", "groups/$b/students", mapOf("students" to listOf(mapOf("kind" to "USER", "id" to user.id)))).expect(200)
		assertEquals(listOf(user.id), teacher.inGroup(b))
		teacher.call("DELETE", "groups/$b/students/CHILD/$farida").expect(404, "NOT_YOUR_STUDENT")
		teacher.call("DELETE", "groups/$b/students/USER/${user.id}").expect(200)
		assertEquals(emptyList(), teacher.inGroup(b))
		// Someone who stops learning with the teacher also leaves the group.
		api.call("DELETE", "/api/children/$farida/teachers/${teacher.id}", token = root).expect(200)
		assertEquals(emptyList(), teacher.inGroup(a))
	}

	@Test
	fun `leaving a group keeps the record, and the student can come back`() {
		val teacher = teacher()
		val session = teacher.session()
		val group = teacher.group(session, "Prep 3 A", weekly("SATURDAY"))
		val child = teacher.child("Omar")
		fun records() = db.queryForObject("select count(*) from group_students where group_id = ? and child_id = ? and left_at is not null", Int::class.java, "$group", "$child")
		fun joined() = api.call("GET", "/api/children/$child/study-groups", token = root).expect(200).body!!.size()

		teacher.assign(group, child).expect(200)
		api.call("DELETE", "/api/children/$child/teachers/${teacher.id}", token = root).expect(200)
		assertEquals(listOf(1, 0), listOf(records(), joined()))
		assertEquals(0, teacher.call("GET", "sessions").body!![0]["studentCount"].asInt())

		api.call("PUT", "/api/children/$child/teachers/${teacher.id}", token = root).expect(200)
		val free = teacher.call("GET", "sessions/$session/students").expect(200).body!!["items"].values().single { it["id"].uuid() == child }
		assertTrue(free["group"].isNull)
		repeat(2) {
			teacher.assign(group, child).expect(200)
			assertEquals(listOf(child), teacher.inGroup(group))
			teacher.call("DELETE", "groups/$group/students/CHILD/$child").expect(200)
		}
		assertEquals(listOf(3, 0), listOf(records(), joined()))
		// Those who left do not keep a teacher from deleting an empty group.
		teacher.call("DELETE", "groups/$group").expect(200)
		teacher.call("DELETE", "sessions/$session").expect(200)
	}

	@Test
	fun `the last seat goes to one student only`() {
		val teacher = teacher()
		val group = teacher.group(teacher.session(), "Private", weekly("THURSDAY"), seats = 1)
		val phones = List(4) { Unique.phone() }
		val pool = Executors.newFixedThreadPool(4)
		try {
			val results = pool.invokeAll(phones.map { Callable { teacher.newStudent(group, it).status } }).map { it.get() }
			assertEquals(listOf(201, 409, 409, 409), results.sorted())
		} finally {
			pool.shutdown()
		}
		assertEquals(1, teacher.inGroup(group).size)
		// Nothing is left of those who were refused.
		assertEquals(1, phones.count { db.queryForObject("select count(*) from users where phone = ?", Int::class.java, it) == 1 })
	}

	@Test
	fun `a new student waits for the parent, who takes over the account by signing up`() {
		val teacher = teacher()
		val group = teacher.group(teacher.session(), "Prep 3 B", weekly("MONDAY"))
		val phone = Unique.phone()
		teacher.newStudent(group, "123").expect(400, "INVALID_PHONE")
		val added = teacher.newStudent(group, phone, extra = mapOf("paysFor" to "FULL_YEAR", "paidInCash" to true)).expect(201).body!!
		assertEquals(listOf("CHILD", "Yara Hisham", "PREP_3", "FULL_YEAR", "true", "135"), listOf("kind", "fullName", "grade", "paysFor", "paidInCash", "pricePerSession").map { added["student"][it].asString() })
		assertTrue(added["invitationSent"].asBoolean())
		assertEquals(listOf(phone, "Test User", "Yara Hisham", "en"), sender.nextInvitation())
		assertFalse(phone in added.toString())
		val child = added["student"]["id"].uuid()

		// The same student again is still one student.
		assertEquals(child, teacher.newStudent(group, phone, " yara ", "HISHAM").expect(201).body!!["student"]["id"].uuid())
		assertEquals(listOf(child), teacher.inGroup(group))
		assertEquals(listOf(child), api.call("GET", "/api/me/students", token = teacher.token).body!!["items"].values().map { it["id"].uuid() })

		// Nobody can sign in to it before the owner of the number signs up.
		sender.clear()
		api.call("POST", "/api/auth/codes", mapOf("phone" to phone, "purpose" to "LOGIN")).expect(202)
		api.call("POST", "/api/auth/password/forgot", mapOf("identifier" to phone))
		assertNull(sender.nextOrNull())
		db.update("delete from phone_codes where phone = ?", phone)
		val parent = register("user", phone).expect(201)
		assertEquals(listOf("Mona Ibrahim", "false", "true", "true"), listOf("fullName", "invited", "hasPassword", "phoneVerified").map { parent.body!!["user"][it].asString() })
		val own = api.call("GET", "/api/me/children", token = parent.access).expect(200).body!!["items"].values().single()
		assertEquals(child, own["id"].uuid())
		assertTrue(own["schoolType"].isNull)
		api.call("PATCH", "/api/me/children/$child", mapOf("schoolType" to "AZHAR"), parent.access).expect(200)
		api.call("POST", "/api/auth/login", mapOf("identifier" to phone, "password" to ApiClient.PASSWORD)).expect(200)
		db.update("delete from phone_codes where phone = ?", phone)
		register("user", phone).expect(409, "PHONE_IN_USE")

		// A parent with an account gets the same answer, and a student they already have is not added twice.
		val again = teacher().let { other -> other.newStudent(other.group(other.session(), "Prep 3 B", weekly("MONDAY")), phone).expect(201).body!! }
		assertEquals(child, again["student"]["id"].uuid())
		assertTrue(again["invitationSent"].asBoolean())
		// Removing the child takes them out of the group.
		api.call("DELETE", "/api/me/children/$child", token = parent.access).expect(200)
		assertEquals(emptyList(), teacher.inGroup(group))
	}

	@Test
	fun `a parent who has an account gets the invited children with the number`() {
		val teacher = teacher()
		val group = teacher.group(teacher.session(), "Prep 3 A", weekly("MONDAY"))
		val phone = Unique.phone()
		val child = teacher.newStudent(group, phone).expect(201).body!!["student"]["id"].uuid()
		val invited = db.queryForObject("select id from users where phone = ?", String::class.java, phone)!!.let(UUID::fromString)
		fun claim(person: Person, number: String = phone): Reply {
			db.update("delete from phone_codes where phone = ?", number)
			sender.clear()
			api.call("POST", "/api/me/phone/code", mapOf("phone" to number), person.token).expect(202)
			return api.call("PUT", "/api/me/phone", mapOf("phone" to number, "code" to sender.next().code), person.token)
		}
		// A center or an admin has no children.
		claim(signIn("ADMIN")).expect(409, "PHONE_IN_USE")
		val parent = signIn("USER")
		fun groups(by: Person = parent, id: UUID = child) = api.call("GET", "/api/me/children/$id/study-groups", token = by.token)
		groups().expect(404, "CHILD_NOT_FOUND")

		val claimed = claim(parent).expect(200).body!!
		assertEquals(listOf(phone, "true", "false"), listOf("phone", "phoneVerified", "invited").map { claimed[it].asString() })
		assertEquals(listOf(child), api.call("GET", "/api/me/children", token = parent.token).expect(200).body!!["items"].values().map { it["id"].uuid() })
		val joined = groups().expect(200).body!!.values().single()
		assertEquals(listOf(teacher.id, group), listOf("teacher", "group").map { joined[it]["id"].uuid() })
		assertEquals("MONDAY", joined["group"]["slots"][0]["day"].asString())
		assertEquals(listOf(child), teacher.inGroup(group))
		assertEquals(0, db.queryForObject("select count(*) from users where id = ?", Int::class.java, "$invited"))
		val log = db.queryForList("select changes from audit_log where kind = 'USER' and record_id = ?", String::class.java, "${parent.id}")
		assertTrue("Yara Hisham" in log.toString(), "$log")

		// The number is now an ordinary one that is taken.
		claim(signIn("USER")).expect(409, "PHONE_IN_USE")
		groups(signIn("USER")).expect(404, "CHILD_NOT_FOUND")
		groups(teacher).expect(403)

		// A teacher can be a parent too.
		val second = Unique.phone()
		val own = teacher.newStudent(group, second, "Omar").expect(201).body!!["student"]["id"].uuid()
		val colleague = teacher()
		assertEquals(setOf("TEACHER", "USER"), claim(colleague, second).expect(200).body!!["roles"].values().map { it.asString() }.toSet())
		assertEquals(own, db.queryForObject("select id from children where user_id = ?", String::class.java, "${colleague.id}")?.let(UUID::fromString))
	}

	@Test
	fun `a teacher does not learn whose number they entered`() {
		val teacher = teacher()
		val session = teacher.session()
		val group = teacher.group(session, "Prep 3 A", weekly("MONDAY"))
		val taken = Unique.phone().also { api.createUser("USER", phone = it, token = root).expect(201) }
		for (phone in listOf(taken, Unique.phone())) teacher.newStudent(group, phone).expect(201)
		val lists = listOf(teacher.call("GET", "sessions/$session/students"), api.call("GET", "/api/me/students", token = teacher.token), teacher.call("GET", "groups/$group"))
		lists.forEach { assertFalse("Test User" in it.expect(200).body.toString(), "${it.body}") }
		val rows = lists[1].body!!["items"].values()
		assertEquals(2, rows.size)
		assertTrue(rows.all { it["managedBy"].isNull })
	}

	@Test
	fun `a student sees their own groups`() {
		val teacher = teacher()
		val group = teacher.group(teacher.session(), "Prep 3 A", weekly("MONDAY"))
		val user = signIn("USER")
		fun groups(by: Person) = api.call("GET", "/api/me/study-groups", token = by.token)
		assertEquals(0, groups(user).expect(200).body!!.size())
		api.call("PUT", "/api/users/${user.id}/teachers/${teacher.id}", token = root).expect(200)
		teacher.call("PUT", "groups/$group/students", mapOf("students" to listOf(mapOf("kind" to "USER", "id" to user.id)))).expect(200)
		assertEquals(group, groups(user).expect(200).body!!.values().single()["group"]["id"].uuid())
		assertEquals(0, groups(signIn("USER")).expect(200).body!!.size())
		groups(teacher).expect(403)
	}

	@Test
	fun `an invited number can still sign up as a teacher, who waits for approval`() {
		val teacher = teacher()
		val phone = Unique.phone()
		teacher.newStudent(teacher.group(teacher.session(), "Prep 3 A", weekly("MONDAY")), phone).expect(201)
		val registered = register("teacher", phone, "subjects" to listOf("MATH")).expect(201).body!!["user"]
		assertEquals("PENDING_APPROVAL", registered["status"].asString())
		assertEquals(setOf("TEACHER", "USER"), registered["roles"].values().map { it.asString() }.toSet())
		assertTrue(registered["permissions"].values().all { it.asString().startsWith("MY_") })
	}

	@Test
	fun `only an approved teacher invites, and only numbers that can be a parent's`() {
		val teacher = teacher()
		val group = teacher.group(teacher.session(), "Prep 3 A", weekly("MONDAY"))
		val otherTeacher = Unique.phone().also { api.createUser("TEACHER", phone = it, token = root).expect(201) }
		teacher.newStudent(group, otherTeacher).expect(409, "PARENT_NOT_ALLOWED")

		sender.canInvite = false
		assertFalse(teacher.newStudent(group, Unique.phone()).expect(201).body!!["invitationSent"].asBoolean())
		assertNull(sender.nextInvitationOrNull())
		sender.canInvite = true

		val phone = Unique.phone()
		db.update("update users set status = 'PENDING_APPROVAL' where id = ?", "${teacher.id}")
		teacher.newStudent(group, phone).expect(409, "TEACHER_NOT_ACTIVE")
		assertNull(sender.nextInvitationOrNull())
		assertEquals(0, db.queryForObject("select count(*) from users where phone = ?", Int::class.java, phone))
		// They can prepare everything else while they wait.
		assertNotNull(teacher.group(teacher.newSession(end.plusDays(1), end.plusDays(99)).expect(201).body!!["id"].uuid(), "Next", weekly("MONDAY")))
	}

	@Test
	fun `a session that has ended can only be read`() {
		val teacher = teacher()
		val session = teacher.session()
		val group = teacher.group(session, "Prep 3 A", weekly("SATURDAY"))
		val child = teacher.child("Omar")
		teacher.assign(group, child).expect(200)
		endSession(session)

		assertEquals("SAVED", teacher.call("GET", "sessions/$session").expect(200).body!!["session"]["status"].asString())
		assertEquals(listOf(child), teacher.inGroup(group))
		for (refused in listOf(
			teacher.call("PATCH", "sessions/$session", mapOf("endDate" to "$end")), teacher.call("DELETE", "sessions/$session"),
			teacher.newGroup(session, "New", weekly("SUNDAY")), teacher.call("PATCH", "groups/$group", mapOf("name" to "New")), teacher.call("DELETE", "groups/$group"),
			teacher.assign(group), teacher.newStudent(group, Unique.phone()), teacher.call("PATCH", "groups/$group/students/CHILD/$child", mapOf("paidInCash" to true)),
			teacher.call("DELETE", "groups/$group/students/CHILD/$child"),
		)) refused.expect(409, "SESSION_ENDED")
		// Its history stays when the student leaves the teacher.
		api.call("DELETE", "/api/children/$child/teachers/${teacher.id}", token = root).expect(200)
		assertEquals(listOf(child), teacher.inGroup(group))
		teacher.newSession().expect(201)
	}

	@Test
	fun `another teacher finds nothing, and others may not look`() {
		val teacher = teacher()
		val session = teacher.session()
		val group = teacher.group(session, "Prep 3 A", weekly("SATURDAY"))
		val child = teacher.child("Omar")
		teacher.assign(group, child).expect(200)
		fun requests(person: Person) = listOf(
			person.call("GET", "sessions/$session"), person.call("PATCH", "sessions/$session", mapOf("endDate" to "$end")), person.call("DELETE", "sessions/$session"),
			person.call("GET", "sessions/$session/students"), person.newGroup(session, "Mine", weekly("SUNDAY")),
		) to listOf(
			person.call("GET", "groups/$group"), person.call("PATCH", "groups/$group", mapOf("name" to "Mine")), person.call("DELETE", "groups/$group"),
			person.assign(group), person.newStudent(group, Unique.phone()), person.call("PATCH", "groups/$group/students/CHILD/$child", mapOf("paidInCash" to true)),
			person.call("DELETE", "groups/$group/students/CHILD/$child"),
		)
		val (sessions, groups) = requests(teacher())
		sessions.forEach { it.expect(404, "SESSION_NOT_FOUND") }
		groups.forEach { it.expect(404, "GROUP_NOT_FOUND") }
		requests(signIn("USER")).toList().flatten().forEach { it.expect(403) }
		assertEquals(listOf(child), teacher.inGroup(group))
	}

	@Test
	fun `an admin sees a teacher's sessions, groups and students`() {
		val teacher = teacher()
		val session = teacher.session()
		val group = teacher.group(session, "Prep 3 A", weekly("SATURDAY"))
		teacher.assign(group, teacher.child("Omar")).expect(200)
		val admin = signIn("ADMIN")
		fun see(path: String, id: UUID = teacher.id, by: Person = admin) = api.call("GET", "/api/users/$id/$path", token = by.token)

		assertEquals(teacher.call("GET", "sessions").body, see("sessions").expect(200).body)
		assertEquals(teacher.call("GET", "sessions/$session").body, see("sessions/$session").expect(200).body)
		assertEquals(teacher.call("GET", "groups/$group").body, see("groups/$group").expect(200).body)
		see("sessions", UNKNOWN).expect(404, "USER_NOT_FOUND")
		val other = teacher().id
		assertEquals(0, see("sessions", other).expect(200).body!!.size())
		see("sessions/$session", other).expect(404, "SESSION_NOT_FOUND")
		see("groups/$group", other).expect(404, "GROUP_NOT_FOUND")
		for (path in listOf("sessions", "sessions/$session", "groups/$group")) {
			see(path, by = teacher).expect(403)
			see(path, by = signIn("USER")).expect(403)
		}
	}

	@Test
	fun `a center sees only the groups of its teachers that meet there, with all their students`() {
		val teacher = teacher()
		val center = api.call("GET", "/api/me/teacher/places-and-prices", token = teacher.token).body!!["places"].values().first { it["place"].asString() == "CENTER" }["centers"][0]["id"].uuid()
		fun desk(center: UUID): Person {
			val email = Unique.email()
			val id = api.createCenterAccount(center, email, root).expect(201).userId
			return Person(id, api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access)
		}
		val desk = desk(center)
		fun see(path: String, id: UUID = teacher.id, by: Person = desk) = api.call("GET", "/api/me/center/teachers/$id/$path", token = by.token)

		val session = teacher.session()
		val here = teacher.group(session, "Here", weekly("SATURDAY"))
		val home = teacher.newGroup(session, "Home", weekly("SUNDAY"), extra = mapOf("place" to "STUDENT_HOME")).expect(201).body!!["id"].uuid()
		val next = teacher.newSession(end.plusDays(1), end.plusDays(99)).expect(201).body!!["id"].uuid()
		teacher.newGroup(next, "Next home", weekly("SUNDAY"), extra = mapOf("place" to "STUDENT_HOME")).expect(201)
		val (ours, other, atHome) = listOf("Adam", "Farida", "Hana").map { teacher.child(it) }
		api.call("PUT", "/api/children/$ours/centers/$center", token = root).expect(200)
		teacher.assign(here, ours, other).expect(200)
		teacher.assign(home, atHome).expect(200)

		val listed = see("sessions").expect(200).body!!.values().single()
		assertEquals(listOf("$session", "1", "2"), listOf("id", "groupCount", "studentCount").map { listed[it].asString() })
		val details = see("sessions/$session").expect(200).body!!
		assertEquals(listed, details["session"])
		assertEquals(listOf("Here"), details["groups"].values().map { it["name"].asString() })
		val group = see("groups/$here").expect(200).body!!
		assertEquals(listOf(ours, other), group["students"].values().map { it["id"].uuid() })
		assertEquals(2, group["group"]["studentCount"].asInt())
		// It can open everyone who comes there, but not those who only learn elsewhere.
		fun student(id: UUID, path: String = "", by: Person = desk) = api.call("GET", "/api/me/center/students/CHILD/$id$path", token = by.token)
		assertEquals(listOf(true, false), listOf(ours, other).map { student(it).expect(200).body!!["ownStudent"].asBoolean() })
		student(atHome).expect(404, "CHILD_NOT_FOUND")
		assertEquals(listOf("Test User", null), listOf(ours, other).map { id -> student(id).body!!["managedBy"].takeUnless { it.isNull }?.asString() })
		// Its lists have the same people, each once. Only its own come with the name of the parent.
		fun lists() = listOf("/api/me/students", "/api/me/center/teachers/${teacher.id}/students").map { path ->
			api.call("GET", path, token = desk.token).expect(200).body!!["items"].values().map { row -> row["id"].uuid() to row["managedBy"].takeUnless { it.isNull }?.asString() }
		}
		lists().forEach { assertEquals(listOf(ours to "Test User", other to null), it) }
		fun counted() = api.call("GET", "/api/me/center", token = desk.token).expect(200).body!!["studentCount"].asInt()
		assertEquals(2, counted())
		assertEquals(listOf(other), api.call("GET", "/api/me/students?search=farida", token = desk.token).body!!["items"].values().map { it["id"].uuid() })
		assertEquals(1, api.call("GET", "/api/centers/$center/students", token = root).expect(200).body!!["totalItems"].asInt())
		student(atHome, "/study-groups").expect(404, "CHILD_NOT_FOUND")
		api.call("DELETE", "/api/me/center/students/CHILD/$other", token = desk.token).expect(404, "STUDENT_NOT_FOUND")
		// A group of the same child elsewhere stays hidden from the center.
		val second = teacher.newSession(end.plusDays(100), end.plusDays(200)).expect(201).body!!["id"].uuid()
		val away = teacher.newGroup(second, "Away", weekly("SUNDAY"), extra = mapOf("place" to "STUDENT_HOME")).expect(201).body!!["id"].uuid()
		teacher.assign(away, ours).expect(200)
		val joined = student(ours, "/study-groups").expect(200).body!!.values().single()
		assertEquals(listOf(teacher.id, session, here), listOf("teacher", "session", "group").map { joined[it]["id"].uuid() })
		assertEquals(1, joined["group"]["slots"].size())
		assertEquals(listOf("ONE_SESSION", "180"), listOf("paysFor", "pricePerSession").map { joined[it].asString() })
		for (path in listOf("children/$ours", "users/${teacher.id}")) {
			api.call("GET", "/api/$path/study-groups", token = desk.token).expect(403)
			api.call("GET", "/api/$path/study-groups", token = teacher.token).expect(403)
		}
		val all = api.call("GET", "/api/children/$ours/study-groups", token = signIn("ADMIN").token).expect(200).body!!.values()
		assertEquals(listOf(away, here), all.map { it["group"]["id"].uuid() })
		assertEquals(0, api.call("GET", "/api/users/${teacher.id}/study-groups", token = root).expect(200).body!!.size())
		api.call("GET", "/api/children/$UNKNOWN/study-groups", token = root).expect(404, "CHILD_NOT_FOUND")
		see("groups/$home").expect(404, "GROUP_NOT_FOUND")
		see("sessions/$next").expect(404, "SESSION_NOT_FOUND")

		// Those who only came for a group leave the lists when its session ends.
		endSession(session)
		lists().forEach { assertEquals(listOf(ours to "Test User"), it) }
		assertEquals(1, counted())

		val elsewhere = desk(api.createCenter("Elsewhere", root))
		for (path in listOf("sessions", "sessions/$session", "groups/$here")) {
			student(ours, by = elsewhere).expect(404, "CHILD_NOT_FOUND")
			see(path, by = elsewhere).expect(404, "USER_NOT_FOUND")
			see(path, by = teacher).expect(403)
			see(path, by = signIn("USER")).expect(403)
		}
	}
}
