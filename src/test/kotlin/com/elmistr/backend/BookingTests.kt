package com.elmistr.backend

import com.elmistr.backend.entities.Season
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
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
class BookingTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var db: JdbcTemplate
	private val api by lazy { ApiClient(mvc, json) }
	private val root by lazy { api.root() }
	private val today = Season.today()

	private fun signIn(email: String): String =
		api.call("POST", "/api/auth/login", mapOf("identifier" to email, "password" to ApiClient.PASSWORD)).expect(200).access

	private inner class Parent {
		val email = Unique.email()
		val id = api.createUser("USER", email, token = root).expect(201).userId
		val token = signIn(email)
		val child = child("Omar")

		fun child(name: String, grade: String = "PREP_3") = api.call(
			"POST", "/api/me/children", mapOf("firstName" to name, "lastName" to "Hassan", "grade" to grade, "schoolType" to "ARABIC"), token,
		).expect(201).body!!["id"].uuid()
		fun call(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/$path", body, token)
		fun body(teacher: Teacher, group: UUID?, length: String = "TERM", sessions: Int? = null, child: UUID? = this.child, vararg more: Pair<String, Any?>) =
			mapOf("teacherId" to teacher.id, "childId" to child, "groupId" to group, "length" to length, "sessions" to sessions) + more
		fun book(teacher: Teacher, group: UUID?, length: String = "TERM", sessions: Int? = null, child: UUID? = this.child, vararg more: Pair<String, Any?>) =
			call("POST", "bookings", body(teacher, group, length, sessions, child, *more))
		fun booking(id: UUID) = call("GET", "bookings/$id").expect(200).body!!
	}

	/** With a season from 30 days ago until in 300 days, who teaches at their home for 150 a session, or 100 in a term. */
	private inner class Teacher {
		val email = Unique.email()
		val id = api.createUser("TEACHER", email, token = root).expect(201).userId
		val token = signIn(email)
		val season: UUID

		init {
			api.call("PATCH", "/api/me/teacher/profile", mapOf("grades" to listOf("PREP_3")), token).expect(200)
			fun price(place: String, one: Int) = mapOf("grade" to "PREP_3", "place" to place, "oneSession" to one, "severalSessions" to 120, "term" to 100, "fullYear" to 90)
			val places = listOf(mapOf("place" to "TEACHER_HOME", "address" to "8 El Nasr Road"), mapOf("place" to "STUDENT_HOME", "maxDistanceKm" to 5), mapOf("place" to "OTHER", "address" to "Online"))
			call("PUT", "places-and-prices", mapOf("places" to places, "prices" to listOf(price("TEACHER_HOME", 150), price("STUDENT_HOME", 200)))).expect(200)
			season = call("POST", "seasons", mapOf("startDate" to "${today.minusDays(30)}", "endDate" to "${today.plusDays(300)}")).expect(201).body!!["id"].uuid()
		}

		fun call(method: String, path: String, body: Any? = null) = api.call(method, "/api/me/teacher/$path", body, token)
		fun weekly(time: String, daysFromNow: Long = 0) = mapOf("day" to today.plusDays(daysFromNow).dayOfWeek.name, "startTime" to time, "minutes" to 60)
		fun slots(vararg slots: Map<String, Any>) = api.slotIds(season, slots.toList(), token)
		fun group(slotIds: List<String>, seats: Int = 5, place: String = "TEACHER_HOME") = call(
			"POST", "seasons/$season/groups", mapOf("name" to "Group ${slotIds.first()}", "grade" to "PREP_3", "place" to place, "seats" to seats, "slotIds" to slotIds),
		).expect(201).body!!["id"].uuid()
		fun accept(booking: UUID, group: UUID? = null) = call("POST", "bookings/$booking/accept", mapOf("groupId" to group))
		fun paid(payment: UUID) = call("POST", "payments/$payment/paid")
		fun students(group: UUID) = call("GET", "groups/$group").expect(200).body!!["students"].values().toList()

		/** Holds the lesson at [time] of today. */
		fun hold(group: UUID, time: String, vararg came: Pair<UUID, String>): UUID {
			val id = call("POST", "groups/$group/sessions", mapOf("startTime" to time)).expect(201).body!!["session"]["id"].uuid()
			mark(id, *came)
			call("POST", "sessions/$id/end").expect(200)
			return id
		}
		fun mark(session: UUID, vararg came: Pair<UUID, String>) =
			call("PUT", "sessions/$session/attendance", mapOf("students" to came.map { (id, how) -> mapOf("kind" to "CHILD", "id" to id, "attendance" to how) })).expect(200)
	}

	private val Reply.booking get() = body!!["booking"]
	private val Reply.id get() = booking["id"].uuid()
	private fun JsonNode.status() = this["booking"]["status"].asString()
	private fun JsonNode.payments() = this["payments"].values().toList()
	private fun JsonNode.numbers(vararg fields: String) = fields.map { this[it].asInt() }
	private fun JsonNode.items() = this["items"].values().toList()

	/** As if the first lesson was today, whatever the time is now, or [ago] days before. */
	private fun startToday(booking: UUID, ago: Long = 0) {
		val first = db.queryForObject("select first_date from bookings where id = ?", LocalDate::class.java, "$booking")!!
		val days = first.toEpochDay() - today.toEpochDay() + ago
		fun move(table: String, column: String, dates: List<String>) = db.queryForList("select * from $table where $column = ?", "$booking").forEach { row ->
			for (date in dates) db.update("update $table set $date = ? where id = ?", (row[date] as java.sql.Date).toLocalDate().minusDays(days), row["id"])
		}
		move("bookings", "id", listOf("first_date", "last_date"))
		move("payments", "booking_id", listOf("first_date", "last_date", "due_date"))
	}

	@Test
	fun `a parent books a term, the teacher accepts and it is paid every four weeks`() {
		val (teacher, parent) = Teacher() to Parent()
		val group = teacher.group(teacher.slots(teacher.weekly("10:00", 2), teacher.weekly("10:00", 4)))
		val options = parent.call("GET", "bookings/options/${teacher.id}?childId=${parent.child}").expect(200).body!!
		assertEquals(listOf(5), options["groups"].values().map { it["seatsLeft"].asInt() })
		assertEquals(2, options["prices"].size())

		val quote = parent.call("POST", "bookings/quote", parent.body(teacher, group)).expect(200).body!!
		assertEquals(listOf(32, 100, 3200), quote.numbers("sessions", "price", "total"))
		val first = today.plusDays(2)
		assertEquals(listOf(800, 800, 800, 800), quote["payments"].values().map { it["amount"].asInt() })
		// The first at the first lesson, and the others the day before their four weeks start.
		assertEquals(listOf(first, first.plusDays(27), first.plusDays(55), first.plusDays(83)).map { "$it" }, quote["payments"].values().map { it["dueDate"].asString() })

		val asked = parent.book(teacher, group, more = arrayOf("note" to " Weak in algebra ")).expect(201)
		assertEquals("WAITING", asked.body!!.status())
		assertEquals("Weak in algebra", asked.booking["note"].asString())
		assertEquals(teacher.season, asked.booking["seasonId"].uuid())
		assertTrue(asked.body.payments().isEmpty())
		assertTrue(teacher.students(group).isEmpty())
		parent.book(teacher, group).expect(409, "BOOKING_EXISTS")
		assertEquals(listOf(asked.id), teacher.call("GET", "bookings?status=WAITING").expect(200).body!!.items().map { it["id"].uuid() })

		val accepted = teacher.accept(asked.id).expect(200).body!!
		assertEquals("ACCEPTED", accepted.status())
		assertTrue(accepted["booking"]["address"].isNull)
		assertEquals(listOf(0, 3200), accepted["booking"].numbers("paid", "notPaid"))
		assertEquals(4, accepted.payments().size)
		assertEquals(listOf("${parent.child}"), teacher.students(group).map { it["id"].asString() })
		teacher.accept(asked.id).expect(409, "BOOKING_NOT_WAITING")
		// The booking says how it is paid.
		teacher.call("PATCH", "groups/$group/students/CHILD/${parent.child}", mapOf("paidInCash" to true)).expect(409, "STUDENT_HAS_BOOKING")

		val payment = accepted.payments().first()["id"].uuid()
		val confirmed = teacher.paid(payment).expect(200).body!!
		assertEquals("CONFIRMED", confirmed.status())
		assertEquals(listOf("PAID", "DUE", "DUE", "DUE"), confirmed.payments().map { it["status"].asString() })
		assertEquals("${teacher.id}", confirmed.payments().first()["markedBy"]["id"].asString())
		assertEquals("8 El Nasr Road", parent.booking(asked.id)["booking"]["address"].asString())
		assertTrue(teacher.students(group).single()["paidInCash"].asBoolean())
		teacher.paid(payment).expect(409, "PAYMENT_NOT_DUE")
		parent.call("POST", "bookings/${asked.id}/cancel").expect(409, "BOOKING_PAID")
		assertEquals(listOf(800, 0, 2400), teacher.call("GET", "payments/totals").expect(200).body!!.numbers("received", "notPaid", "upcoming"))
		assertEquals(listOf(0, 2400), teacher.call("GET", "payments/totals?to=${today.minusDays(1)}").expect(200).body!!.numbers("received", "upcoming"))

		assertEquals("ACCEPTED", teacher.call("DELETE", "payments/$payment/paid").expect(200).body!!.status())
		assertFalse(teacher.students(group).single()["paidInCash"].asBoolean())
		// Later prices do not change it.
		db.update("update teacher_prices set term = 999 where user_id = ?", "${teacher.id}")
		assertEquals(listOf(100, 3200), parent.booking(asked.id)["booking"].numbers("price", "total"))
	}

	@Test
	fun `a missed session of a term is taken off the next payment`() {
		val (teacher, parent) = Teacher() to Parent()
		val group = teacher.group(teacher.slots(teacher.weekly("00:00"), teacher.weekly("01:00")))
		val id = parent.book(teacher, group).expect(201).id
		teacher.accept(id).expect(200)
		startToday(id)
		teacher.paid(parent.booking(id).payments().first()["id"].uuid()).expect(200)
		val session = teacher.hold(group, "00:00", parent.child to "ABSENT")
		teacher.hold(group, "01:00", parent.child to "LATE")
		fun payments() = parent.booking(id).payments().map { it.numbers("sessions", "missed", "amount") }
		assertEquals(listOf(listOf(8, 0, 800), listOf(8, 1, 700), listOf(8, 0, 800), listOf(8, 0, 800)), payments())
		// A correction counts too.
		teacher.mark(session, parent.child to "PRESENT")
		assertEquals(listOf(8, 0, 800), payments()[1])
		teacher.mark(session, parent.child to "ABSENT")

		// Eight were paid and one was used, so seven come back.
		val ended = teacher.call("POST", "bookings/$id/end").expect(200).body!!
		assertEquals("ENDED", ended.status())
		assertEquals(listOf("PAID", "CANCELLED", "CANCELLED", "CANCELLED"), ended.payments().map { it["status"].asString() })
		assertEquals(listOf(7, 700), ended["refunds"].single().numbers("sessions", "amount"))
		assertTrue(teacher.students(group).isEmpty())
		teacher.call("DELETE", "payments/${ended.payments().first()["id"].asString()}/paid").expect(409, "BOOKING_CLOSED")

		val refund = ended["refunds"].single()["id"].uuid()
		parent.call("PUT", "refunds/$refund", mapOf("received" to true)).expect(409, "REFUND_NOT_DONE")
		assertEquals(700, teacher.call("GET", "payments/totals").body!!["toRefund"].asInt())
		teacher.call("POST", "refunds/$refund/refunded", mapOf("method" to "CASH")).expect(200)
		teacher.call("POST", "refunds/$refund/refunded", mapOf("method" to "CASH")).expect(409, "REFUND_DONE")
		assertEquals(listOf(0, 700), parent.call("GET", "payments/totals").body!!.numbers("toRefund", "refunded"))
		assertEquals("NOT_RECEIVED", parent.call("PUT", "refunds/$refund", mapOf("received" to false)).expect(200).body!!["status"].asString())
		assertEquals(1, teacher.call("GET", "refunds?status=NOT_RECEIVED").expect(200).body!!["totalItems"].asInt())
		teacher.call("POST", "refunds/$refund/refunded", mapOf("method" to "TRANSFER")).expect(200)
		assertEquals("REFUNDED", parent.call("PUT", "refunds/$refund", mapOf("received" to true)).expect(200).body!!["status"].asString())
	}

	@Test
	fun `several sessions are paid once, and a missed one is used later`() {
		val (teacher, parent) = Teacher() to Parent()
		val group = teacher.group(teacher.slots(teacher.weekly("00:00"), teacher.weekly("01:00"), teacher.weekly("02:00")))
		parent.book(teacher, group, "SEVERAL_SESSIONS").expect(400, "VALIDATION_FAILED")
		parent.book(teacher, group, "TERM", sessions = 3).expect(400, "VALIDATION_FAILED")
		val id = parent.book(teacher, group, "SEVERAL_SESSIONS", sessions = 2).expect(201).id
		teacher.accept(id).expect(200)
		startToday(id)
		val payment = parent.booking(id).payments().single()
		assertEquals(listOf(2, 240), payment.numbers("sessions", "amount"))
		teacher.hold(group, "00:00", parent.child to "ABSENT")
		assertEquals(240, parent.booking(id).payments().single()["amount"].asInt())
		teacher.paid(payment["id"].uuid()).expect(200)
		teacher.hold(group, "01:00", parent.child to "PRESENT")
		assertEquals("CONFIRMED", parent.booking(id).status())
		val last = teacher.hold(group, "02:00", parent.child to "PRESENT")
		assertEquals("FINISHED", parent.booking(id).status())
		teacher.mark(last, parent.child to "ABSENT")
		assertEquals("CONFIRMED", parent.booking(id).status())
		teacher.mark(last, parent.child to "PRESENT")

		// They are still in the group, so another booking can follow, and does not count the lessons before it.
		val next = parent.book(teacher, group, "ONE_SESSION").expect(201).id
		teacher.accept(next).expect(200)
		assertEquals(listOf(1, 150), parent.booking(next).payments().single().numbers("sessions", "amount"))
		assertEquals("ACCEPTED", parent.booking(next).status())
		teacher.call("DELETE", "groups/$group/students/CHILD/${parent.child}").expect(200)
		val removed = parent.booking(next)
		assertEquals(listOf("ENDED", "CANCELLED"), listOf(removed.status(), removed.payments().single()["status"].asString()))
		assertTrue(removed["refunds"].isEmpty)
	}

	@Test
	fun `sessions that were used but not paid stay to be paid`() {
		val (teacher, parent) = Teacher() to Parent()
		val group = teacher.group(teacher.slots(teacher.weekly("00:00"), teacher.weekly("01:00")))
		val id = parent.book(teacher, group).expect(201).id
		teacher.accept(id).expect(200)
		startToday(id)
		teacher.hold(group, "00:00", parent.child to "PRESENT")
		val cancelled = parent.call("POST", "bookings/$id/cancel").expect(200).body!!
		assertEquals("CANCELLED", cancelled.status())
		assertEquals(listOf("DUE", "CANCELLED", "CANCELLED", "CANCELLED"), cancelled.payments().map { it["status"].asString() })
		assertEquals(listOf(1, 100), cancelled.payments().first().numbers("sessions", "amount"))
		assertTrue(teacher.students(group).isEmpty())
		val paid = teacher.paid(cancelled.payments().first()["id"].uuid()).expect(200).body!!
		assertEquals(listOf("CANCELLED", "PAID"), listOf(paid.status(), paid.payments().first()["status"].asString()))
	}

	@Test
	fun `free times need a group with exactly these, or another one is offered`() {
		val (teacher, parent) = Teacher() to Parent()
		val (a, b, c) = teacher.slots(teacher.weekly("10:00", 1), teacher.weekly("10:00", 3), teacher.weekly("12:00", 3))
		fun ask(vararg slots: String, place: String? = "STUDENT_HOME", length: String = "TERM") = parent.book(teacher, null, length, more = arrayOf("slotIds" to slots.toList(), "place" to place))
		ask(a, place = null).expect(400, "BOOKING_NEEDS_TIMES")
		parent.book(teacher, null).expect(400, "BOOKING_NEEDS_TIMES")
		ask(a, b, c).expect(400, "VALIDATION_FAILED")
		ask("$UNKNOWN").expect(409, "BOOKING_TIME_TAKEN")
		ask(a, place = "OTHER").expect(409, "BOOKING_NO_PRICE")
		ask(a, place = "CENTER").expect(400, "PLACE_NOT_TAUGHT")
		val id = ask(a, b, length = "ONE_SESSION").expect(201).id
		assertEquals(200, parent.booking(id)["booking"]["price"].asInt())
		teacher.accept(id).expect(400, "VALIDATION_FAILED")
		val other = teacher.group(listOf(c), seats = 1)
		teacher.accept(id, other).expect(409, "BOOKING_OTHER_GROUP")

		val offered = teacher.call("POST", "bookings/$id/offer", mapOf("groupId" to other)).expect(200).body!!
		assertEquals("OFFERED", offered.status())
		assertEquals(150, offered["booking"]["total"].asInt())
		assertEquals(200, offered["booking"]["asked"]["total"].asInt())
		// The seat is held.
		val second = Parent()
		second.book(teacher, other).expect(409, "GROUP_FULL")
		assertEquals("ACCEPTED", parent.call("POST", "bookings/$id/accept-offer").expect(200).body!!.status())
		assertEquals(1, teacher.students(other).size)

		// Accepted with the group that the teacher made for them.
		val asked = second.book(teacher, null, more = arrayOf("slotIds" to listOf(a, b), "place" to "STUDENT_HOME")).expect(201).id
		assertEquals("ACCEPTED", teacher.accept(asked, teacher.group(listOf(a, b), place = "STUDENT_HOME")).expect(200).body!!.status())
		Parent().book(teacher, null, more = arrayOf("slotIds" to listOf(a), "place" to "STUDENT_HOME")).expect(409, "BOOKING_TIME_TAKEN")
	}

	@Test
	fun `a request is declined, or closes by itself after a day`() {
		val (teacher, parent) = Teacher() to Parent()
		val group = teacher.group(teacher.slots(teacher.weekly("10:00", 3)))
		val declined = teacher.call(
			"POST", "bookings/${parent.book(teacher, group).expect(201).id}/decline", mapOf("reason" to "TOO_FAR", "message" to "Sorry", "suggestedGroupId" to group),
		).expect(200).booking
		assertEquals(listOf("DECLINED", "TOO_FAR", "Sorry"), listOf("status", "declineReason", "message").map { declined[it].asString() })
		assertEquals("$group", declined["suggestedGroup"]["id"].asString())

		val late = parent.book(teacher, group).expect(201).id
		db.update("update bookings set answer_by = timestampadd(day, -2, answer_by) where id = ?", "$late")
		assertEquals("NOT_ANSWERED", parent.booking(late).status())
		teacher.accept(late).expect(409, "BOOKING_NOT_WAITING")
		assertEquals(0, teacher.call("GET", "bookings?status=WAITING").body!!["totalItems"].asInt())
		assertEquals(1, teacher.call("GET", "bookings?status=NOT_ANSWERED").body!!["totalItems"].asInt())
		val again = parent.book(teacher, group).expect(201).id
		assertEquals("CANCELLED", parent.call("POST", "bookings/$again/cancel").expect(200).body!!.status())
		parent.call("POST", "bookings/$again/cancel").expect(409, "BOOKING_CLOSED")
	}

	@Test
	fun `a late payment keeps the seat for 7 days`() {
		val (teacher, parent) = Teacher() to Parent()
		val group = teacher.group(teacher.slots(teacher.weekly("10:00", 1)))
		val id = parent.book(teacher, group).expect(201).id
		val payment = teacher.accept(id).expect(200).body!!.payments().first()["id"].uuid()
		teacher.call("POST", "payments/$payment/more-time").expect(409, "PAYMENT_NOT_LATE")
		startToday(id, ago = 7)
		assertTrue(parent.booking(id)["booking"]["late"].asBoolean())
		assertEquals(1, teacher.call("GET", "payments?status=LATE").expect(200).body!!["totalItems"].asInt())
		teacher.call("POST", "payments/$payment/free-seat").expect(409, "SEAT_STILL_KEPT")
		startToday(id, ago = 8)
		assertEquals("${today.plusDays(7)}", teacher.call("POST", "payments/$payment/more-time").expect(200).body!!.payments().first()["seatKeptUntil"].asString())
		teacher.call("POST", "payments/$payment/free-seat").expect(409, "SEAT_STILL_KEPT")
		db.update("update payments set extended_until = ? where id = ?", today.minusDays(1), "$payment")
		assertEquals("NOT_PAID", teacher.call("POST", "payments/$payment/free-seat").expect(200).body!!.status())
		assertTrue(teacher.students(group).isEmpty())
	}

	@Test
	fun `a booked student moves only where it costs the same, and is not removed without looking at the money`() {
		val (teacher, parent) = Teacher() to Parent()
		val group = teacher.group(teacher.slots(teacher.weekly("10:00", 1)))
		val same = teacher.group(teacher.slots(teacher.weekly("12:00", 1)))
		val more = teacher.group(teacher.slots(teacher.weekly("14:00", 1), teacher.weekly("14:00", 2)))
		val home = teacher.group(teacher.slots(teacher.weekly("16:00", 1)), place = "STUDENT_HOME")
		val id = parent.book(teacher, group).expect(201).id
		teacher.accept(id).expect(200)
		fun move(to: UUID) = teacher.call("PUT", "groups/$to/students", mapOf("students" to listOf(mapOf("kind" to "CHILD", "id" to parent.child))))
		for (refused in listOf(more, home)) move(refused).expect(409, "BOOKING_OTHER_PRICE")
		assertEquals(1, teacher.students(group).size)
		move(same).expect(200)
		assertEquals("$same", parent.booking(id)["booking"]["group"]["id"].asString())
		assertTrue(parent.booking(id).payments().all { it["group"]["id"].asString() == "$same" })

		parent.call("DELETE", "children/${parent.child}").expect(409, "STUDENT_HAS_BOOKING")
		api.call("DELETE", "/api/children/${parent.child}/teachers/${teacher.id}", token = root).expect(409, "STUDENT_HAS_BOOKING")
		teacher.call("PUT", "groups/$same/students", mapOf("students" to emptyList<Any>())).expect(200)
		assertEquals("ENDED", parent.booking(id).status())
		parent.call("DELETE", "children/${parent.child}").expect(200)
		assertEquals("Omar Hassan", parent.booking(id)["booking"]["student"]["fullName"].asString())
	}

	@Test
	fun `a teacher makes a booking for a student of their own`() {
		val (teacher, parent) = Teacher() to Parent()
		val group = teacher.group(teacher.slots(teacher.weekly("10:00", 1)))
		api.call("PUT", "/api/children/${parent.child}/teachers/${teacher.id}", token = root).expect(200)
		fun assign() = teacher.call("POST", "groups/$group/students/CHILD/${parent.child}/booking", mapOf("length" to "SEVERAL_SESSIONS", "sessions" to 8))
		assign().expect(404, "NOT_YOUR_STUDENT")
		teacher.call("PUT", "groups/$group/students", mapOf("students" to listOf(mapOf("kind" to "CHILD", "id" to parent.child)))).expect(200)
		val made = assign().expect(201)
		assertEquals(listOf(8, 960), made.booking.numbers("sessions", "total"))
		assertEquals("${parent.id}", made.booking["parent"]["id"].asString())
		assertEquals("ACCEPTED", parent.booking(made.id).status())
		assign().expect(409, "BOOKING_EXISTS")
	}

	@Test
	fun `the last seat goes to one booking only`() {
		val teacher = Teacher()
		val group = teacher.group(teacher.slots(teacher.weekly("10:00", 1)), seats = 1)
		val ids = List(3) { Parent().book(teacher, group).expect(201).id }
		val pool = Executors.newFixedThreadPool(3)
		val answers = try {
			pool.invokeAll(ids.map { Callable { teacher.accept(it) } }).map { it.get() }
		} finally {
			pool.shutdown()
		}
		assertEquals(listOf(200, 409, 409), answers.map { it.status }.sorted())
		assertEquals(setOf("GROUP_FULL"), answers.mapNotNull { it.code }.toSet())
		assertEquals(1, teacher.students(group).size)
		// Those that were refused still wait.
		assertEquals(2, teacher.call("GET", "bookings?status=WAITING").body!!["totalItems"].asInt())
	}

	@Test
	fun `everyone sees only their own, and admins see all`() {
		val (teacher, parent) = Teacher() to Parent()
		val (stranger, other) = Teacher() to Parent()
		val group = teacher.group(teacher.slots(teacher.weekly("10:00", 1)))
		val id = parent.book(teacher, group).expect(201).id
		val payment = teacher.accept(id).expect(200).body!!.payments().first()["id"].uuid()
		other.call("GET", "bookings/$id").expect(404, "BOOKING_NOT_FOUND")
		other.call("POST", "bookings/$id/cancel").expect(404, "BOOKING_NOT_FOUND")
		stranger.call("GET", "bookings/$id").expect(404, "BOOKING_NOT_FOUND")
		stranger.call("POST", "bookings/$id/end").expect(404, "BOOKING_NOT_FOUND")
		stranger.paid(payment).expect(404, "PAYMENT_NOT_FOUND")
		other.book(teacher, group, child = parent.child).expect(404, "CHILD_NOT_FOUND")
		for (path in listOf("bookings", "payments", "refunds")) {
			assertEquals(0, other.call("GET", path).expect(200).body!!["totalItems"].asInt())
			assertEquals(0, stranger.call("GET", path).expect(200).body!!["totalItems"].asInt())
			api.call("GET", "/api/$path", token = teacher.token).expect(403)
		}

		fun admin(path: String) = api.call("GET", "/api/$path", token = root).expect(200).body!!
		teacher.paid(payment).expect(200)
		assertEquals(listOf("$id"), admin("bookings?teacherId=${teacher.id}&status=CONFIRMED&search=omar").items().map { it["id"].asString() })
		assertEquals(0, admin("bookings?teacherId=${teacher.id}&search=nobody").items().size)
		assertEquals(listOf(400), admin("payments?userId=${parent.id}&status=PAID").items().map { it["amount"].asInt() })
		assertEquals(3, admin("payments?userId=${parent.id}&from=${today.plusDays(2)}")["totalItems"].asInt())
		assertEquals(listOf(400, 0, 1200), admin("payments/totals?teacherId=${teacher.id}").numbers("received", "notPaid", "upcoming"))
		assertEquals(4, admin("bookings/$id").payments().size)
		assertEquals(0, admin("refunds?userId=${parent.id}")["totalItems"].asInt())
	}

	@Test
	fun `a teacher who takes no new students can only be booked by their own`() {
		val (teacher, parent) = Teacher() to Parent()
		val group = teacher.group(teacher.slots(teacher.weekly("10:00", 1)))
		db.update("update users set taking_new_students = false where id = ?", "${teacher.id}")
		parent.book(teacher, group).expect(409, "TEACHER_NOT_BOOKABLE")
		api.call("PUT", "/api/children/${parent.child}/teachers/${teacher.id}", token = root).expect(200)
		parent.book(teacher, group).expect(201)
		parent.book(teacher, group, child = parent.child("Mona", "PREP_1")).expect(409, "TEACHER_NOT_BOOKABLE")
		db.update("update users set taking_new_students = true where id = ?", "${teacher.id}")
		parent.book(teacher, group, child = parent.child("Laila", "PREP_1")).expect(409, "STUDENT_OTHER_GRADE")
		parent.book(teacher, group, "FULL_YEAR", child = parent.child("Ali")).expect(201).booking.let { assertEquals(32, it["sessions"].asInt()) }
	}

	@Test
	fun `an admin lists and manages the plans of all teachers`() {
		val teacher = Teacher()
		val name = "Plan${UUID.randomUUID().toString().take(8)}"
		db.update("update users set first_name = ? where id = ?", name, "${teacher.id}")
		fun list(query: String = "") = api.call("GET", "/api/subscriptions?search=$name$query", token = root).expect(200).body!!.items()
		fun states() = listOf("ACTIVE", "ENDING", "ENDED", "EXPIRED", "FREE").filter { list("&state=$it").isNotEmpty() }
		assertEquals(listOf("FREE"), states())
		assertEquals(1, list("&plan=FREE").size)
		api.call("POST", "/api/users/${teacher.id}/plan", mapOf("plan" to "START", "period" to "MONTH"), root).expect(201)
		assertEquals(listOf("ACTIVE"), states())
		assertEquals(listOf("START", "ACTIVE", "MONTH"), list("&plan=START").single().let { row -> listOf("plan", "state", "period").map { row[it].asString() } })
		assertTrue(list("&plan=FREE").isEmpty())
		db.update("update teacher_plans set end_date = ? where teacher_id = ?", today.plusDays(7), "${teacher.id}")
		assertEquals(listOf("ENDING"), states())
		assertEquals("ENDING", list().single()["state"].asString())
		api.call("DELETE", "/api/users/${teacher.id}/plan", token = root).expect(200)
		assertEquals(listOf("ENDED"), states())
		assertEquals("START", list().single()["ended"]["plan"].asString())
		db.update("update teacher_plans set stopped_at = null, start_date = ?, end_date = ? where teacher_id = ?", today.minusDays(40), today.minusDays(8), "${teacher.id}")
		assertEquals(listOf("EXPIRED"), states())
		assertEquals(listOf("START", "MONTH", "${today.minusDays(8)}"), list("&plan=START").single()["expired"].let { row -> listOf("plan", "period", "endDate").map { row[it].asString() } })
		assertTrue(list("&plan=FREE").isEmpty())
		// Another plan came after it.
		api.call("POST", "/api/users/${teacher.id}/plan", mapOf("plan" to "PRO", "period" to "MONTH"), root).expect(201)
		assertEquals(listOf(0, 1), listOf("START", "PRO").map { list("&plan=$it").size })
		api.call("DELETE", "/api/users/${teacher.id}/plan", token = root).expect(200)
		assertEquals(listOf(0, 1), listOf("START", "PRO").map { list("&plan=$it").size })
		assertNull(list().single()["endDate"].takeUnless { it.isNull })
	}
}
