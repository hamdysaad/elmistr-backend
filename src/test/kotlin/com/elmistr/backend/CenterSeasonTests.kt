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
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

@SpringBootTest
@AutoConfigureMockMvc
@Import(FakeSenderConfig::class)
@ActiveProfiles("test")
class CenterSeasonTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	private val api by lazy { ApiClient(mvc, json) }
	private val root by lazy { api.root() }
	private val today = Season.today()
	private val start = today.minusDays(10)
	private val end = today.plusDays(100)

	private class Person(val id: UUID, val token: String)

	private fun signIn(email: String) = api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access
	private fun person(role: String): Person {
		val email = Unique.email()
		return Person(api.createUser(role, email, token = root).expect(201).userId, signIn(email))
	}
	private fun Person.call(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/$path", body, token)

	private inner class Desk(name: String = "El Nour") {
		val center = api.createCenter(name, root)
		val token = Unique.email().let { api.createCenterAccount(center, it, root).expect(201); signIn(it) }

		fun call(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/center/$path", body, token)
		fun newSeason(from: LocalDate = start, to: LocalDate = end) = call("POST", "seasons", mapOf("startDate" to "$from", "endDate" to "$to"))
		fun season() = newSeason().expect(201).body!!["id"].uuid()
		fun addSlots(season: UUID, vararg slots: Map<String, Any>) =
			call("POST", "seasons/$season/slots", mapOf("slots" to slots.toList())).expect(201).body!!.values().map { it["id"].uuid() }
		fun free(season: UUID) = call("GET", "seasons/$season/slots").expect(200).body!!.values().filter { it["group"].isNull }.map { it["startTime"].asString() }
		/** With slots that are added first. */
		fun newGroup(season: UUID, teacher: Person, name: String, vararg slots: Map<String, Any>, seats: Int = 12) = groupWith(season, teacher, name, addSlots(season, *slots), seats)
		fun groupWith(season: UUID, teacher: Person, name: String, slotIds: List<UUID>, seats: Int = 12) = call(
			"POST", "seasons/$season/groups", mapOf("teacherId" to teacher.id, "name" to name, "grade" to "PREP_3", "seats" to seats, "slotIds" to slotIds),
		)
		fun group(season: UUID, teacher: Person, name: String, vararg slots: Map<String, Any>) = newGroup(season, teacher, name, *slots).expect(201).body!!["id"].uuid()
		fun child(firstName: String): UUID {
			val body = mapOf("firstName" to firstName, "lastName" to "Hassan", "grade" to "PREP_3", "schoolType" to "ARABIC")
			val id = person("USER").call("POST", "children", body).expect(201).body!!["id"].uuid()
			api.call("PUT", "/api/children/$id/centers/$center", token = root).expect(200)
			return id
		}
		fun assign(group: UUID, vararg children: UUID) = call("PUT", "groups/$group/students", mapOf("students" to children.map { mapOf("kind" to "CHILD", "id" to it) }))
	}

	private fun teacher(vararg desks: Desk): Person = person("TEACHER").also { teacher ->
		teacher.call("PATCH", "teacher/profile", mapOf("grades" to listOf("PREP_3"))).expect(200)
		val places = listOf(mapOf("place" to "CENTER", "centerIds" to desks.map { it.center }), mapOf("place" to "STUDENT_HOME", "maxDistanceKm" to 5))
		val price = mapOf("grade" to "PREP_3", "place" to "CENTER", "oneSession" to 180, "severalSessions" to 170, "term" to 150, "fullYear" to 135)
		teacher.call("PUT", "teacher/places-and-prices", mapOf("places" to places, "prices" to listOf(price))).expect(200)
	}
	private fun Person.ownGroup(name: String, vararg slots: Map<String, Any>, from: LocalDate = start, to: LocalDate = end): UUID {
		val season = call("POST", "teacher/seasons", mapOf("startDate" to "$from", "endDate" to "$to")).expect(201).body!!["id"].uuid()
		return call("POST", "teacher/seasons/$season/groups", mapOf("name" to name, "grade" to "PREP_3", "place" to "STUDENT_HOME", "seats" to 5, "slotIds" to api.slotIds(season, slots.toList(), token)))
			.expect(201).body!!["id"].uuid()
	}
	private fun weekly(time: String, daysFromNow: Long = 0) = mapOf("day" to today.plusDays(daysFromNow).dayOfWeek.name, "startTime" to time, "minutes" to 60)
	private fun ids(list: JsonNode) = list.values().map { it["id"].uuid() }

	@Test
	fun `a center has its own seasons, which do not overlap`() {
		val desk = Desk()
		desk.newSeason(end, start).expect(400, "INVALID_SEASON_DATES")
		val season = desk.newSeason().expect(201).body!!
		val id = season["id"].uuid()
		assertEquals(desk.center, season["center"]["id"].uuid())
		desk.newSeason(end, end.plusDays(5)).expect(409, "SEASON_OVERLAP")
		val next = desk.newSeason(end.plusDays(1), end.plusDays(50)).expect(201).body!!["id"].uuid()
		assertEquals(listOf(next, id), ids(desk.call("GET", "seasons").expect(200).body!!))
		desk.call("PATCH", "seasons/$id", mapOf("endDate" to "${end.plusDays(1)}")).expect(409, "SEASON_OVERLAP")
		desk.call("PATCH", "seasons/$id", mapOf("endDate" to "${end.minusDays(1)}")).expect(200)
		desk.call("DELETE", "seasons/$next").expect(200)

		// Another center and a teacher can use the same dates, and see only their own.
		val other = Desk()
		other.season()
		val teacher = teacher(desk)
		teacher.ownGroup("Home", weekly("10:00"))
		assertEquals(1, other.call("GET", "seasons").body!!.size())
		for (reply in listOf(other.call("GET", "seasons/$id"), other.call("PATCH", "seasons/$id", mapOf("endDate" to "$end")), other.call("DELETE", "seasons/$id"))) {
			reply.expect(404, "SEASON_NOT_FOUND")
		}
		val own = teacher.call("GET", "teacher/seasons").expect(200).body!!
		assertEquals(1, own.size())
		assertTrue(own[0]["center"].isNull)
		api.call("GET", "/api/me/center/seasons", token = teacher.token).expect(403)
	}

	@Test
	fun `a center makes groups for its teachers, who only give the lessons`() {
		val desk = Desk()
		val (mona, sara) = List(2) { teacher(desk) }
		val season = desk.season()
		val group = desk.newGroup(season, mona, "Maths", weekly("10:00"), weekly("12:00", 1)).expect(201).body!!
		val id = group["id"].uuid()
		assertEquals(listOf("CENTER", "El Nour", "180", "${mona.id}"), listOf(group["place"], group["center"]["name"], group["price"]["oneSession"], group["teacher"]["id"]).map { it.asString() })
		val science = desk.group(season, sara, "Science", weekly("10:00"))
		desk.newGroup(season, teacher(Desk()), "Stranger", weekly("15:00")).expect(404, "USER_NOT_FOUND")
		desk.newGroup(season, mona, "Clash", weekly("10:30")).expect(409, "SLOT_TAKEN")
		desk.call("DELETE", "seasons/$season").expect(409, "SEASON_HAS_GROUPS")

		// A student can be in one group of each teacher. They become a student of both.
		val (omar, nour) = listOf("Omar", "Nour").map(desk::child)
		desk.assign(id, omar, nour).expect(200)
		desk.assign(science, omar).expect(200)
		assertEquals(2, desk.call("GET", "groups/$id").expect(200).body!!["students"].size())
		assertEquals(2, mona.call("GET", "students").expect(200).body!!["totalItems"].asInt())
		desk.assign(id, Desk().child("Ziad")).expect(404, "STUDENT_NOT_FOUND")
		desk.call("PATCH", "groups/$id", mapOf("seats" to 1)).expect(409, "GROUP_FULL")
		desk.call("DELETE", "groups/$id").expect(409, "GROUP_HAS_STUDENTS")
		assertEquals(150, desk.call("PATCH", "groups/$id/students/CHILD/$omar", mapOf("paysFor" to "TERM")).expect(200).body!!["pricePerSession"].asInt())

		// The teacher finds the season with only their own group, and cannot change it.
		val seen = mona.call("GET", "teacher/seasons").expect(200).body!!.values().single()
		assertEquals(listOf("El Nour", "1", "2"), listOf(seen["center"]["name"], seen["groupCount"], seen["studentCount"]).map { it.asString() })
		assertEquals(listOf(id), ids(mona.call("GET", "teacher/seasons/$season").expect(200).body!!["groups"]))
		assertEquals(2, mona.call("GET", "teacher/seasons/$season/students").expect(200).body!!["totalItems"].asInt())
		mona.call("GET", "teacher/groups/$science").expect(404, "GROUP_NOT_FOUND")
		for (reply in listOf(
			mona.call("PATCH", "teacher/seasons/$season", mapOf("endDate" to "$end")), mona.call("DELETE", "teacher/seasons/$season"),
			mona.call("PATCH", "teacher/groups/$id", mapOf("name" to "Mine")), mona.call("DELETE", "teacher/groups/$id"),
			mona.call("PUT", "teacher/groups/$id/students", mapOf("students" to emptyList<Any>())),
		)) reply.expect(409, "SEASON_OF_CENTER")

		val session = mona.call("POST", "teacher/groups/$id/sessions", mapOf("startTime" to "10:00")).expect(201).body!!
		assertEquals(listOf(180, 150), session["students"].values().map { it["pricePerSession"].asInt() })
		assertEquals(1, desk.call("GET", "teachers/${mona.id}/sessions").expect(200).body!!["totalItems"].asInt())
		assertEquals(listOf(season), ids(desk.call("GET", "teachers/${mona.id}/seasons").expect(200).body!!))
		assertEquals(0, sara.call("GET", "teacher/sessions").expect(200).body!!["totalItems"].asInt())
		assertEquals(listOf("Science"), sara.call("GET", "teacher/sessions/today").expect(200).body!!.values().map { it["group"]["name"].asString() })
		desk.call("PATCH", "seasons/$season", mapOf("startDate" to "${today.plusDays(1)}")).expect(409, "SEASON_HAS_SESSIONS")

		// Leaving the center also means leaving its groups.
		desk.call("DELETE", "students/CHILD/$omar").expect(200)
		assertEquals(listOf(nour), ids(desk.call("GET", "groups/$id").expect(200).body!!["students"]))
		assertEquals(0, desk.call("GET", "groups/$science").expect(200).body!!["students"].size())
	}

	@Test
	fun `a teacher is in one place at a time, and a center does not learn where`() {
		val desk = Desk()
		val teacher = teacher(desk)
		teacher.ownGroup("Secret group", weekly("10:00"), from = start, to = today.plusDays(20))
		val season = desk.season()
		val refused = desk.newGroup(season, teacher, "Maths", weekly("10:30")).expect(409, "TEACHER_BUSY").body!!
		assertFalse("Secret group" in refused["message"].asString())
		// A single lesson after the teacher's own season has ended is free.
		val later = generateSequence(today) { it.plusDays(7) }.first { it > today.plusDays(20) }
		desk.group(season, teacher, "Revision", mapOf("date" to "$later", "startTime" to "10:00", "minutes" to 60))
		// A free slot of the teacher is not in the way of a center, but no group can take it after that.
		val own = teacher.call("GET", "teacher/seasons").body!!.values().single { it["center"].isNull }["id"].uuid()
		val noon = api.slotIds(own, listOf(weekly("12:00")), teacher.token)
		desk.group(season, teacher, "Maths", weekly("12:00"))
		val clash = mapOf("name" to "Home", "grade" to "PREP_3", "place" to "STUDENT_HOME", "seats" to 1, "slotIds" to noon)
		assertTrue("Maths" in teacher.call("POST", "teacher/seasons/$own/groups", clash).expect(409, "SLOT_TAKEN").body!!["message"].asString())
		noon.forEach { teacher.call("DELETE", "teacher/slots/$it").expect(200) }
		assertTrue("Maths" in api.addSlots(own, listOf(weekly("12:30")), teacher.token).expect(409, "SLOT_TAKEN").body!!["message"].asString())
		api.addSlots(season, listOf(weekly("20:00")), teacher.token).expect(409, "SEASON_OF_CENTER")
		// Longer dates would bring the two together.
		teacher.call("PATCH", "teacher/seasons/$own", mapOf("endDate" to "$end")).expect(409, "SLOT_TAKEN")
	}

	@Test
	fun `a center and a teacher who take the same time at once cannot both have it`() {
		val desk = Desk()
		val teacher = teacher(desk)
		val season = desk.season()
		teacher.ownGroup("Morning", weekly("08:00"))
		val own = teacher.call("GET", "teacher/seasons").body!![0]["id"].uuid()
		val pool = Executors.newFixedThreadPool(2)
		try {
			for (hour in 10..14) {
				val home = mapOf("name" to "Home $hour", "grade" to "PREP_3", "place" to "STUDENT_HOME", "seats" to 1, "slotIds" to api.slotIds(own, listOf(weekly("$hour:00")), teacher.token))
				val statuses = pool.invokeAll(listOf(
					Callable { desk.newGroup(season, teacher, "Center $hour", weekly("$hour:00")).status },
					Callable { teacher.call("POST", "teacher/seasons/$own/groups", home).status },
				)).map { it.get() }.sorted()
				assertEquals(listOf(201, 409), statuses)
			}
		} finally {
			pool.shutdownNow()
		}
	}

	@Test
	fun `deleted seasons and groups of a center can be restored`() {
		val desk = Desk("Smart Center")
		val teacher = teacher(desk)
		val season = desk.season()
		val group = desk.group(season, teacher, "Maths", weekly("10:00"))
		desk.call("DELETE", "groups/$group").expect(200)
		desk.call("DELETE", "seasons/$season").expect(200)
		fun restore(kind: String, id: UUID) = api.call("POST", "/api/deleted/$kind/$id/restore", token = root)
		val listed = api.call("GET", "/api/deleted/SEASON?search=smart", token = root).expect(200).body!!["items"].values().single { it["id"].uuid() == season }
		assertEquals("Smart Center", listed["name"].asString())
		assertTrue(listed["owner"].isNull)
		restore("GROUP", group).expect(409, "RESTORE_SEASON_FIRST")
		val other = desk.season()
		restore("SEASON", season).expect(409, "RESTORE_DATES_TAKEN")
		desk.call("DELETE", "seasons/$other").expect(200)
		restore("SEASON", season).expect(200)
		restore("GROUP", group).expect(200)
		assertEquals(listOf(group), ids(desk.call("GET", "seasons/$season").expect(200).body!!["groups"]))
	}

	@Test
	fun `a center adds slots first, and then groups that take one or more`() {
		val desk = Desk()
		val (mona, sara) = List(2) { teacher(desk) }
		val season = desk.season()
		val (ten, alsoTen, noon) = desk.addSlots(season, weekly("10:00"), weekly("10:00"), weekly("12:00"))
		assertEquals(listOf("10:00", "10:00", "12:00"), desk.free(season))
		desk.groupWith(season, mona, "None", emptyList()).expect(400, "VALIDATION_FAILED")
		desk.groupWith(season, mona, "Twice at ten", listOf(ten, alsoTen)).expect(409, "SLOT_TAKEN")
		val maths = desk.groupWith(season, mona, "Maths", listOf(ten, noon)).expect(201).body!!["id"].uuid()
		desk.groupWith(season, sara, "Science", listOf(ten)).expect(409, "SLOT_TAKEN")
		// Another teacher can be there at the same time, but not the same one.
		desk.groupWith(season, mona, "Clash", listOf(alsoTen)).expect(409, "SLOT_TAKEN")
		desk.groupWith(season, sara, "Science", listOf(alsoTen)).expect(201)
		assertEquals(emptyList(), desk.free(season))

		// Moving a slot moves the group, unless its teacher is busy then. One in a group is not deleted.
		desk.call("PUT", "slots/$noon", weekly("10:30")).expect(409, "SLOT_TAKEN")
		sara.ownGroup("Home", weekly("15:00"))
		desk.call("PUT", "slots/$alsoTen", weekly("15:30")).expect(409, "TEACHER_BUSY")
		assertEquals("Maths", desk.call("PUT", "slots/$noon", weekly("15:30")).expect(200).body!!["group"]["name"].asString())
		assertEquals(listOf("10:00", "15:30"), desk.call("GET", "groups/$maths").expect(200).body!!["group"]["slots"].values().map { it["startTime"].asString() })
		desk.call("DELETE", "slots/$noon").expect(409, "SLOT_IN_GROUP")
		desk.call("PATCH", "groups/$maths", mapOf("slotIds" to listOf(ten))).expect(200)
		assertEquals(listOf("15:30"), desk.free(season))
		desk.call("DELETE", "slots/$noon").expect(200)
		desk.call("DELETE", "slots/$noon").expect(404, "SLOT_NOT_FOUND")

		// The slots of a deleted group are free again, until it is restored. Another one at that time stays.
		desk.addSlots(season, weekly("10:00"))
		desk.call("DELETE", "groups/$maths").expect(200)
		assertEquals(listOf("10:00", "10:00"), desk.free(season))
		api.call("POST", "/api/deleted/GROUP/$maths/restore", token = root).expect(200)
		assertEquals(listOf("10:00"), desk.free(season))

		val other = Desk()
		other.call("GET", "seasons/$season/slots").expect(404, "SEASON_NOT_FOUND")
		for (reply in listOf(other.call("PUT", "slots/$ten", weekly("20:00")), other.call("DELETE", "slots/$ten"))) reply.expect(404, "SLOT_NOT_FOUND")
	}

	@Test
	fun `an admin manages the seasons of a center and of a teacher`() {
		val email = Unique.email()
		api.createUser("ADMIN", email, token = root).expect(201)
		val admin = signIn(email)
		fun call(method: String, path: String, body: Any? = null) = api.call(method, "/api/$path", body, admin)
		val dates = mapOf("startDate" to "$start", "endDate" to "$end")
		val desk = Desk()
		val teacher = teacher(desk)
		val child = desk.child("Omar")
		val students = mapOf("students" to listOf(mapOf("kind" to "CHILD", "id" to child)))

		for ((base, more) in listOf("centers/${desk.center}" to mapOf("teacherId" to teacher.id), "users/${teacher.id}" to mapOf("place" to "STUDENT_HOME"))) {
			val season = call("POST", "$base/seasons", dates).expect(201).body!!["id"].uuid()
			call("POST", "$base/seasons", dates).expect(409, "SEASON_OVERLAP")
			call("PATCH", "$base/seasons/$season", mapOf("endDate" to "${end.minusDays(1)}")).expect(200)
			val hour = if (base.startsWith("centers")) 10 else 14
			val slots = call("POST", "$base/seasons/$season/slots", mapOf("slots" to listOf(weekly("$hour:00"), weekly("${hour + 2}:00")))).expect(201).body!!.values().map { it["id"].uuid() }
			call("PUT", "$base/slots/${slots[1]}", weekly("${hour + 1}:00")).expect(200)
			val group = call("POST", "$base/seasons/$season/groups", more + mapOf("name" to "Maths", "grade" to "PREP_3", "seats" to 5, "slotIds" to slots)).expect(201).body!!["id"].uuid()
			call("PUT", "$base/groups/$group/students", students).expect(200)
			assertEquals("Omar Hassan", call("GET", "$base/groups/$group").expect(200).body!!["students"][0]["fullName"].asString())
			call("PATCH", "$base/groups/$group/students/CHILD/$child", mapOf("paysFor" to "TERM")).expect(200)
			call("PATCH", "$base/groups/$group", mapOf("name" to "Algebra", "slotIds" to slots.take(1))).expect(200)
			assertEquals(listOf("Algebra", null), call("GET", "$base/seasons/$season/slots").expect(200).body!!.values().map { slot -> slot["group"].takeUnless { it.isNull }?.get("name")?.asString() })
			call("DELETE", "$base/slots/${slots[1]}").expect(200)
			call("DELETE", "$base/groups/$group").expect(409, "GROUP_HAS_STUDENTS")
			call("PUT", "$base/groups/$group/students", mapOf("students" to emptyList<Any>())).expect(200)
			call("DELETE", "$base/seasons/$season").expect(409, "SEASON_HAS_GROUPS")
			call("DELETE", "$base/groups/$group").expect(200)
			call("DELETE", "$base/seasons/$season").expect(200)
			assertEquals(0, call("GET", "$base/seasons").expect(200).body!!.size())
		}

		// The season of a center is changed at the center, and only a teacher has seasons.
		val season = desk.season()
		desk.group(season, teacher, "Maths", weekly("10:00"))
		call("PATCH", "users/${teacher.id}/seasons/$season", dates).expect(409, "SEASON_OF_CENTER")
		call("POST", "users/${person("USER").id}/seasons", dates).expect(409, "NOT_A_TEACHER")
		call("GET", "centers/$UNKNOWN/seasons").expect(404, "CENTER_NOT_FOUND")
		call("POST", "centers/$UNKNOWN/seasons", dates).expect(404, "CENTER_NOT_FOUND")

		fun found(path: String) = call("GET", path).expect(200).body!!["totalItems"].asInt()
		assertEquals(listOf(1, 0, 1, 0, 1), listOf("centers/${desk.center}/students?search=OMAR", "centers/${desk.center}/students?search=zz", "users/${teacher.id}/students?search=omar",
			"users/${teacher.id}/students?search=zz", "centers/${desk.center}/teachers").map(::found))
	}

	@Test
	fun `admins list the groups and sessions of everyone, and a center those that meet there`() {
		val (desk, other) = Desk() to Desk()
		val word = Unique.email().substringBefore('@').takeLast(8)
		val teacher = teacher(desk)
		val season = desk.season()
		val maths = desk.group(season, teacher, "Maths $word", weekly("10:00"))
		desk.assign(maths, desk.child("Omar")).expect(200)
		val home = teacher.ownGroup("Home $word", weekly("15:00"))
		fun ids(reply: Reply, of: String) = reply.expect(200).body!!["items"].values().map { it[of]["id"].uuid() }
		fun admin(path: String) = api.call("GET", "/api/$path", token = root)

		assertEquals(listOf(home, maths), ids(admin("groups?search=$word&sort=name"), "group"))
		assertEquals(emptyList(), ids(admin("groups?search=$word&status=SAVED"), "group"))
		assertEquals(2, ids(admin("groups?search=${word.uppercase()}&status=OPEN&grade=PREP_3"), "group").size)
		assertEquals(emptyList(), ids(admin("groups?search=$word&grade=SEC_1"), "group"))
		assertEquals(1, admin("groups?search=$word&size=1").expect(200).body!!["items"].size())
		admin("groups?sort=grade").expect(400, "INVALID_SORT")
		assertEquals(listOf(maths), ids(desk.call("GET", "groups?search=$word"), "group"))
		assertEquals(emptyList(), ids(other.call("GET", "groups"), "group"))
		val listed = desk.call("GET", "groups").expect(200).body!!["items"][0]
		assertEquals(listOf("OPEN", "El Nour", "0"), listOf(listed["season"]["status"], listed["seasonCenter"]["name"], listed["progress"]["sessionCount"]).map { it.asString() })

		val session = teacher.call("POST", "teacher/groups/$maths/sessions", mapOf("startTime" to "10:00")).expect(201).body!!["session"]["id"].uuid()
		assertEquals(listOf(session), ids(admin("sessions?search=$word&status=RUNNING&from=$today&to=$today"), "session"))
		for (none in listOf("status=ENDED", "from=${today.plusDays(1)}", "to=${today.minusDays(1)}", "grade=SEC_1")) assertEquals(emptyList(), ids(admin("sessions?search=$word&$none"), "session"))
		assertEquals(listOf(session), ids(admin("sessions?search=$word&grade=PREP_3"), "session"))
		val held = desk.call("GET", "sessions").expect(200).body!!["items"].values().single()
		assertEquals(listOf(session, teacher.id), listOf(held["session"]["id"].uuid(), held["teacher"]["id"].uuid()))
		assertEquals(emptyList(), ids(other.call("GET", "sessions"), "session"))

		// By season, also a teacher's own one with a group that meets at the center.
		val own = admin("groups?search=Home $word").expect(200).body!!["items"][0]["season"]["id"].uuid()
		assertEquals(listOf(maths), ids(admin("groups?seasonId=$season"), "group"))
		assertEquals(listOf(home), ids(admin("groups?seasonId=$own"), "group"))
		assertEquals(listOf(session), ids(admin("sessions?seasonId=$season"), "session"))
		assertEquals(emptyList(), ids(admin("sessions?seasonId=$own"), "session"))
		val ofTeacher = admin("groups/seasons?id=$own").expect(200).body!!["items"].values().single()
		assertEquals(teacher.id, ofTeacher["teacher"]["id"].uuid())
		assertTrue(ofTeacher["center"].isNull)
		assertEquals(listOf(season), ids(admin("groups/seasons?id=$season&search=EL NOUR"), "season"))
		assertEquals(emptyList(), ids(admin("groups/seasons?id=$season&search=$word"), "season"))
		assertEquals(listOf(season), ids(desk.call("GET", "groups/seasons"), "season"))
		assertEquals(emptyList(), ids(other.call("GET", "groups/seasons"), "season"))
		admin("groups/seasons?size=0").expect(400, "INVALID_PAGE")

		// Also after the teacher has left the center.
		api.call("DELETE", "/api/centers/${desk.center}/teachers/${teacher.id}", token = root).expect(200)
		assertEquals(1, desk.call("GET", "sessions/$session").expect(200).body!!["students"].size())
		desk.call("GET", "groups/$maths").expect(200)
		desk.call("GET", "groups/$home").expect(404, "GROUP_NOT_FOUND")
		other.call("GET", "sessions/$session").expect(404, "SESSION_NOT_FOUND")
		teacher.call("GET", "center/groups").expect(403)
		api.call("GET", "/api/groups", token = teacher.token).expect(403)
	}
}
