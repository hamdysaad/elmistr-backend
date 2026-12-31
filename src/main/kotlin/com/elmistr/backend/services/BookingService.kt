package com.elmistr.backend.services

import com.elmistr.backend.entities.Booking
import com.elmistr.backend.entities.Child
import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.Student
import com.elmistr.backend.entities.TeacherPrice
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.BookingStatus
import com.elmistr.backend.enums.PaidWith
import com.elmistr.backend.enums.RefundMethod
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.InvalidFieldsException
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.BookingRepository
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.SeasonRepository
import com.elmistr.backend.repositories.TeacherPriceRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.AssignBookingRequest
import com.elmistr.backend.requests.BookingRequest
import com.elmistr.backend.requests.DeclineBookingRequest
import com.elmistr.backend.responses.BookableSlot
import com.elmistr.backend.responses.BookingDetailsResponse
import com.elmistr.backend.responses.BookingOptionsResponse
import com.elmistr.backend.responses.BookingQuoteResponse
import com.elmistr.backend.responses.PersonOption
import com.elmistr.backend.responses.RefundResponse
import com.elmistr.backend.responses.SLOT_ORDER
import com.elmistr.backend.responses.toResponse
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * Parents ask a teacher for a place in a group or for free times, and the teacher answers. Only in the teacher's own seasons.
 * With cash the student is in the group as soon as the teacher accepts, and the first payment is brought to the first lesson.
 * Every change locks the teacher first, so the last seat goes to one booking only.
 */
@Service
@Transactional
class BookingService(
	private val bookings: BookingRepository,
	private val users: UserRepository,
	private val children: ChildRepository,
	private val seasons: SeasonRepository,
	private val groups: TeachingGroupRepository,
	private val prices: TeacherPriceRepository,
	private val slots: SlotService,
	private val groupService: TeachingGroupService,
	private val groupStudents: GroupStudentService,
	private val payments: PaymentService,
	private val lists: BookingListService,
	private val payouts: PayoutService,
) : BaseService() {

	@Transactional(readOnly = true)
	fun options(userId: UUID, teacherId: UUID, childId: UUID?): BookingOptionsResponse {
		val teacher = teacher(teacherId, userId)
		val grade = student(userId, childId).second
		val open = seasons.findByTeacherIdOrderByStartDateDesc(teacherId).filter { it.endDate > Season.today() }.sortedBy { it.startDate }
		return BookingOptionsResponse(
			PersonOption(teacherId, teacher.fullName), teacher.takingNewStudents,
			open.flatMap { season -> season.groups.filter { groupService.fits(grade, it.grade) }.sortedBy { it.name }.map(lists::bookable) },
			open.flatMap { season -> slots.free(season).filter { it.isAhead() }.sortedWith(SLOT_ORDER).map { BookableSlot(it.toResponse(), season.requireId(), season.endDate) } },
			prices.findByUserId(teacherId).filter { grade == null || it.grade == grade }.map { it.toResponse() }, payouts.waysToPay(teacherId),
		)
	}

	/** Checks the same as [request], and saves nothing. */
	@Transactional(readOnly = true)
	fun quote(userId: UUID, request: BookingRequest): BookingQuoteResponse {
		val wanted = read(userId, request)
		val planned = wanted.schedule.payments(wanted.price)
		return BookingQuoteResponse(wanted.schedule.lessons.size, wanted.price, wanted.schedule.lessons.size * wanted.price, planned)
	}

	fun request(userId: UUID, request: BookingRequest): BookingDetailsResponse {
		lock(request.teacherId)
		val wanted = read(userId, request)
		val booking = Booking(
			wanted.teacher, wanted.user, request.childId, wanted.studentName, wanted.grade, wanted.season, wanted.group?.requireId(), wanted.place, request.length,
			wanted.schedule.lessons.size, wanted.price, request.note?.trim()?.ifEmpty { null }, answerBy(wanted.slots, wanted.schedule), wanted.slots.map { it.requireId() }.toMutableSet(), request.payWith ?: PaidWith.CASH,
		)
		return lists.details(bookings.saveAndFlush(booking))
	}

	/** Takes back a request, or a booking that is not paid yet. */
	fun cancel(userId: UUID, id: UUID): BookingDetailsResponse {
		val booking = findOfParent(userId, id)
		when (booking.statusAt(Instant.now())) {
			BookingStatus.WAITING, BookingStatus.OFFERED -> booking.close(BookingStatus.CANCELLED)
			BookingStatus.ACCEPTED -> leave(booking, BookingStatus.CANCELLED)
			BookingStatus.CONFIRMED -> throw ConflictException(ErrorCode.BOOKING_PAID)
			else -> throw ConflictException(ErrorCode.BOOKING_CLOSED)
		}
		return saved(booking)
	}

	/** The parent agrees to the group that the teacher offered. */
	fun acceptOffer(userId: UUID, id: UUID): BookingDetailsResponse {
		val booking = findOfParent(userId, id)
		if (booking.statusAt(Instant.now()) != BookingStatus.OFFERED) throw ConflictException(ErrorCode.BOOKING_NOT_WAITING)
		return start(booking, groups.findByIdOrNull(checkNotNull(booking.groupId)).orNotFound(ErrorCode.GROUP_NOT_FOUND))
	}

	/** With a [groupId] when the parent asked for free times: the group that the teacher made for them. */
	fun accept(teacherId: UUID, id: UUID, groupId: UUID?): BookingDetailsResponse {
		val booking = findWaiting(teacherId, id)
		val group = groupService.findOpen(teacherId, groupId ?: booking.groupId ?: throw InvalidFieldsException(mapOf("groupId" to "validation.required")))
		val asked = if (booking.groupId != null) group.id == booking.groupId
		else group.place == booking.place && group.slots.map { it.requireId() }.toSet() == booking.slotIds
		if (!asked) throw ConflictException(ErrorCode.BOOKING_OTHER_GROUP)
		return start(booking, group)
	}

	/** Another group than the parent asked for. Its seat is held until they answer. */
	fun offer(teacherId: UUID, id: UUID, groupId: UUID): BookingDetailsResponse {
		val booking = findWaiting(teacherId, id)
		val group = groupService.findOpen(teacherId, groupId)
		if (group.season.id != booking.season.id) throw NotFoundException(ErrorCode.GROUP_NOT_FOUND)
		requireSeat(group, booking.studentGrade)
		val schedule = schedule(group.slots, group.season, booking.length, booking.askedSessions, tomorrow())
		booking.groupId = groupId
		booking.place = group.place
		booking.price = price(teacherId, group.grade, group.place, booking.length)
		booking.sessions = schedule.lessons.size
		booking.total = booking.sessions * booking.price
		booking.answeredAt = now()
		booking.answerBy = answerBy(group.slots, schedule)
		booking.status = BookingStatus.OFFERED
		return saved(booking)
	}

	fun decline(teacherId: UUID, id: UUID, request: DeclineBookingRequest): BookingDetailsResponse {
		val booking = findWaiting(teacherId, id)
		booking.suggestedGroupId = request.suggestedGroupId?.also { groupService.findOpen(teacherId, it) }
		booking.declineReason = request.reason
		booking.message = request.message?.trim()?.ifEmpty { null }
		booking.answeredAt = now()
		booking.close(BookingStatus.DECLINED)
		return saved(booking)
	}

	/** For a student whom the teacher put in a group without a request. The price is that of now, and counts from the next lesson. */
	fun assign(teacherId: UUID, groupId: UUID, kind: StudentKind, studentId: UUID, request: AssignBookingRequest): BookingDetailsResponse {
		val group = groupService.findOpen(teacherId, groupId)
		val seat = group.students.find { it.isFor(kind, studentId) }.orNotFound(ErrorCode.NOT_YOUR_STUDENT)
		requireNoOther(teacherId, group.season, studentId)
		requireCount(request.length, request.sessions)
		val child = seat.child
		val booking = Booking(
			group.teacher, seat.user ?: users.findByIdOrNull(checkNotNull(child).userId).orNotFound(ErrorCode.USER_NOT_FOUND), child?.requireId(), seat.fullName, seat.studentGrade,
			group.season, groupId, group.place, request.length, request.sessions ?: 1, price(teacherId, group.grade, group.place, request.length), null, now(),
			group.slots.map { it.requireId() }.toMutableSet(),
		)
		// What was marked by hand before is replaced by the payments.
		return start(booking, group)
	}

	/** The student leaves the group. What was paid and not used is refunded. Also possible after the season, when seats stay as they were. */
	fun end(teacherId: UUID, id: UUID): BookingDetailsResponse {
		val booking = findOfTeacher(teacherId, id)
		if (!booking.status.isRunning) throw ConflictException(ErrorCode.BOOKING_CLOSED)
		leave(booking, BookingStatus.ENDED)
		return saved(booking)
	}

	/** When a payment is late and the seat was kept long enough. */
	fun freeSeat(teacherId: UUID, paymentId: UUID): BookingDetailsResponse {
		val booking = payments.requireMayFree(teacherId, paymentId)
		leave(booking, if (booking.status == BookingStatus.ACCEPTED) BookingStatus.NOT_PAID else BookingStatus.ENDED)
		return saved(booking)
	}

	/** Frees the seats of bookings that were not paid online in time. */
	fun findUnpaid(): List<UUID> = bookings.findUnpaid(Instant.now().minus(LATE_NEWS))

	fun closeUnpaid(id: UUID) {
		lock(bookings.findTeacherId(id) ?: return)
		val booking = bookings.findByIdOrNull(id) ?: return
		val payBy = booking.payBy ?: return
		if (booking.status == BookingStatus.ACCEPTED && payBy < Instant.now().minus(LATE_NEWS)) leave(booking, BookingStatus.NOT_PAID)
	}

	fun markPaid(teacherId: UUID, paymentId: UUID) = saved(payments.markPaid(teacherId, paymentId))
	fun undoPaid(teacherId: UUID, paymentId: UUID) = saved(payments.undoPaid(teacherId, paymentId))
	fun giveMoreTime(teacherId: UUID, paymentId: UUID) = saved(payments.giveMoreTime(teacherId, paymentId))
	fun markRefunded(teacherId: UUID, refundId: UUID, method: RefundMethod): RefundResponse = lists.respond(payments.markRefunded(teacherId, refundId, method))
	fun confirmRefund(userId: UUID, refundId: UUID, received: Boolean): RefundResponse = lists.respond(payments.confirmRefund(userId, refundId, received))

	private fun leave(booking: Booking, status: BookingStatus) {
		val group = booking.groupId?.let { groups.findByIdOrNull(it) }?.takeIf { it.season.endDate >= Season.today() }
		val seat = group?.students?.find { it.isFor(booking.kind, booking.studentId) }
		if (group == null || seat == null) payments.close(booking, status) else groupStudents.leave(group, seat, status)
	}

	/** The seat is taken, and the lessons and payments are fixed. */
	private fun start(booking: Booking, group: TeachingGroup): BookingDetailsResponse {
		if (group.season.endDate < Season.today()) throw ConflictException(ErrorCode.SEASON_ENDED)
		val now = now()
		val laterToday = group.slots.any { it.isOn(Season.today()) && Season.momentOf(Season.today(), it.startMinute) > now }
		val schedule = schedule(group.slots, group.season, booking.length, booking.sessions, if (laterToday && booking.payWith == PaidWith.CASH) Season.today() else tomorrow())
		booking.groupId = group.requireId()
		booking.sessions = schedule.lessons.size
		booking.total = booking.sessions * booking.price
		booking.firstDate = schedule.lessons.first()
		booking.lastDate = schedule.lessons.last()
		booking.answeredAt = booking.answeredAt ?: now
		if (booking.payWith == PaidWith.ONLINE) booking.payBy = beforeFirst(group.slots, schedule, TIME_TO_PAY)
		booking.status = BookingStatus.ACCEPTED
		bookings.saveAndFlush(booking)
		groupStudents.join(group, booking)
		payments.plan(booking, schedule.payments(booking.price))
		return saved(booking)
	}

	private fun saved(booking: Booking): BookingDetailsResponse {
		bookings.flush()
		return lists.details(booking)
	}

	private class Wanted(
		val teacher: User, val user: User, val studentName: String, val grade: String?, val season: Season, val group: TeachingGroup?, val place: TeachingPlace,
		val slots: List<GroupSlot>, val price: Int, val schedule: LessonSchedule,
	)

	private fun read(userId: UUID, request: BookingRequest): Wanted {
		val teacher = teacher(request.teacherId, userId)
		val (student, grade) = student(userId, request.childId)
		if (!teacher.takingNewStudents && student.teachers.none { it.id == teacher.id }) throw ConflictException(ErrorCode.TEACHER_NOT_BOOKABLE)
		if ((request.groupId == null) == (request.slotIds == null) || (request.place == null) != (request.slotIds == null)) throw BadRequestException(ErrorCode.BOOKING_NEEDS_TIMES)
		requireCount(request.length, request.sessions)
		if ((request.payWith ?: PaidWith.CASH) !in payouts.waysToPay(teacher.requireId())) throw ConflictException(ErrorCode.PAYMENT_WAY_OFF)
		val user = users.findByIdOrNull(userId).orNotFound(ErrorCode.USER_NOT_FOUND)
		val name = if (student is User) student.fullName else (student as Child).fullName
		val open = seasons.findByTeacherIdOrderByStartDateDesc(teacher.requireId()).filter { it.endDate > Season.today() }
		val group = request.groupId?.let { id -> open.flatMap { it.groups }.find { it.id == id }.orNotFound(ErrorCode.GROUP_NOT_FOUND) }
		group?.let { requireSeat(it, grade) }
		val slots = group?.slots?.toList() ?: freeSlots(open, checkNotNull(request.slotIds))
		val season = group?.season ?: slots.first().season
		requireNoOther(teacher.requireId(), season, request.childId ?: userId)
		val place = group?.place ?: checkNotNull(request.place)
		// Prices can be left from a place that the teacher no longer offers, but not the other way round.
		if (teacher.teachingPlaces.none { it.place == place }) throw BadRequestException(ErrorCode.PLACE_NOT_TAUGHT)
		return Wanted(
			teacher, user, name, grade, season, group, place, slots, price(teacher.requireId(), group?.grade ?: grade, place, request.length),
			schedule(slots, season, request.length, request.sessions, tomorrow()),
		)
	}

	/** In one season, and not at the same time. */
	private fun freeSlots(open: List<Season>, ids: Set<UUID>): List<GroupSlot> {
		val found = open.map { season -> slots.free(season).filter { it.id in ids && it.isAhead() } }.find { it.isNotEmpty() }.orEmpty()
		if (found.size != ids.size || (found.size == 2 && found[0].overlaps(found[1]))) throw ConflictException(ErrorCode.BOOKING_TIME_TAKEN)
		return found
	}

	private fun requireSeat(group: TeachingGroup, grade: String?) {
		if (!groupService.fits(grade, group.grade)) throw ConflictException(ErrorCode.STUDENT_OTHER_GRADE)
		if (lists.seatsLeft(group) <= 0) throw ConflictException(ErrorCode.GROUP_FULL)
	}

	private fun requireCount(length: BookingLength, sessions: Int?) {
		if ((length == BookingLength.SEVERAL_SESSIONS) != (sessions != null)) throw InvalidFieldsException(mapOf("sessions" to "validation.invalid"))
	}

	private fun requireNoOther(teacherId: UUID, season: Season, studentId: UUID) {
		val now = Instant.now()
		if (bookings.findOfStudent(teacherId, season.requireId(), studentId).any { it.statusAt(now).isOpen }) throw ConflictException(ErrorCode.BOOKING_EXISTS)
	}

	private fun schedule(slots: Collection<GroupSlot>, season: Season, length: BookingLength, count: Int?, from: LocalDate): LessonSchedule =
		LessonSchedule(slots, season, length, count, from).also { if (!it.fits) throw ConflictException(ErrorCode.BOOKING_TOO_LONG) }

	private fun price(teacherId: UUID, grade: String?, place: TeachingPlace, length: BookingLength): Int {
		val price: TeacherPrice? = prices.findByUserId(teacherId).find { it.grade == grade && it.place == place }
		return price?.of(length) ?: throw ConflictException(ErrorCode.BOOKING_NO_PRICE)
	}

	private fun answerBy(slots: Collection<GroupSlot>, schedule: LessonSchedule): Instant = beforeFirst(slots, schedule, TIME_TO_ANSWER)

	/** That [time] from now, but never after the first lesson starts. */
	private fun beforeFirst(slots: Collection<GroupSlot>, schedule: LessonSchedule, time: Duration): Instant {
		val first = schedule.lessons.first()
		return minOf(now().plus(time), Season.momentOf(first, slots.filter { it.isOn(first) }.minOf { it.startMinute }))
	}

	private fun GroupSlot.isAhead() = onlyOn?.let { it > Season.today() } != false

	/** Someone else, who is active. */
	private fun teacher(id: UUID, userId: UUID): User =
		users.findByIdOrNull(id)?.takeIf { it.id != userId && it.status == UserStatus.ACTIVE && RoleName.TEACHER in it.roleNames() }.orNotFound(ErrorCode.USER_NOT_FOUND)

	/** With their grade. Another user's child is "not found". */
	private fun student(userId: UUID, childId: UUID?): Pair<Student, String?> {
		if (childId == null) return users.findByIdOrNull(userId).orNotFound(ErrorCode.USER_NOT_FOUND).let { it to it.grade }
		return children.findByIdAndUserId(childId, userId).orNotFound(ErrorCode.CHILD_NOT_FOUND).let { it to it.grade }
	}

	private fun findOfParent(userId: UUID, id: UUID): Booking {
		lock(bookings.findTeacherId(id).orNotFound(ErrorCode.BOOKING_NOT_FOUND))
		return bookings.findByIdOrNull(id)?.takeIf { it.user.id == userId }.orNotFound(ErrorCode.BOOKING_NOT_FOUND)
	}

	private fun findOfTeacher(teacherId: UUID, id: UUID): Booking {
		lock(teacherId)
		return bookings.findByIdOrNull(id)?.takeIf { it.teacher.id == teacherId }.orNotFound(ErrorCode.BOOKING_NOT_FOUND)
	}

	private fun findWaiting(teacherId: UUID, id: UUID): Booking =
		findOfTeacher(teacherId, id).also { if (it.statusAt(Instant.now()) != BookingStatus.WAITING) throw ConflictException(ErrorCode.BOOKING_NOT_WAITING) }

	private fun lock(teacherId: UUID) = users.findLockedById(teacherId).orNotFound(ErrorCode.USER_NOT_FOUND)
	private fun tomorrow() = Season.today().plusDays(1)

	/** As precise as the database. */
	private fun now(): Instant = Instant.now().truncatedTo(ChronoUnit.MICROS)

	private companion object {
		val TIME_TO_ANSWER: Duration = Duration.ofHours(24)
		val TIME_TO_PAY: Duration = Duration.ofHours(48)
		/** The payment company can need a while to tell us about a payment of the last minute. */
		val LATE_NEWS: Duration = Duration.ofMinutes(10)
	}
}
