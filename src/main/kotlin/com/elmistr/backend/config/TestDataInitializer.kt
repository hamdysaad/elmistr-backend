package com.elmistr.backend.config

import com.elmistr.backend.entities.Center
import com.elmistr.backend.entities.GroupSession
import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.GroupStudent
import com.elmistr.backend.entities.PlanPayment
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.StorePurchase
import com.elmistr.backend.entities.TeacherPlan
import com.elmistr.backend.entities.Student
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.Attendance
import com.elmistr.backend.enums.Behavior
import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.CenterMediaKind
import com.elmistr.backend.enums.DeclineReason
import com.elmistr.backend.enums.PayoutKind
import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.enums.PlanPeriod
import com.elmistr.backend.enums.Relation
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.SchoolType
import com.elmistr.backend.enums.StorePurchaseStatus
import com.elmistr.backend.enums.StoreType
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeacherFileKind
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.ApiException
import com.elmistr.backend.repositories.BookingRepository
import com.elmistr.backend.repositories.CenterMediaRepository
import com.elmistr.backend.repositories.CenterRepository
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.GroupSessionRepository
import com.elmistr.backend.repositories.PaymentRepository
import com.elmistr.backend.repositories.PayoutAccountRepository
import com.elmistr.backend.repositories.PlanPaymentRepository
import com.elmistr.backend.repositories.SeasonRepository
import com.elmistr.backend.repositories.StorePurchaseRepository
import com.elmistr.backend.repositories.TeacherPlanRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.AssignBookingRequest
import com.elmistr.backend.requests.BookingRequest
import com.elmistr.backend.requests.CheckPayoutAccountRequest
import com.elmistr.backend.requests.CreateCenterGroupRequest
import com.elmistr.backend.requests.CreateChildRequest
import com.elmistr.backend.requests.CreateGroupRequest
import com.elmistr.backend.requests.CreateSeasonRequest
import com.elmistr.backend.requests.CreateSlotsRequest
import com.elmistr.backend.requests.DeclineBookingRequest
import com.elmistr.backend.requests.GivePlanRequest
import com.elmistr.backend.requests.GroupStudentsRequest
import com.elmistr.backend.requests.NewStudentRequest
import com.elmistr.backend.requests.PayoutAccountRequest
import com.elmistr.backend.requests.PlaceRequest
import com.elmistr.backend.requests.PlacesAndPricesRequest
import com.elmistr.backend.requests.PriceRequest
import com.elmistr.backend.requests.SlotRequest
import com.elmistr.backend.requests.StudentReference
import com.elmistr.backend.requests.TeacherReviewRequest
import com.elmistr.backend.requests.UpdateGroupStudentRequest
import com.elmistr.backend.requests.UpdateTeacherProfileRequest
import com.elmistr.backend.responses.BookingDetailsResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.services.BookingService
import com.elmistr.backend.services.CenterMediaService
import com.elmistr.backend.services.CenterSeasonService
import com.elmistr.backend.services.CenterService
import com.elmistr.backend.services.ChildService
import com.elmistr.backend.services.GroupStudentService
import com.elmistr.backend.services.MembershipService
import com.elmistr.backend.services.PayoutService
import com.elmistr.backend.services.PlacesAndPricesService
import com.elmistr.backend.services.PlanService
import com.elmistr.backend.services.SeasonService
import com.elmistr.backend.services.SlotService
import com.elmistr.backend.services.TeacherProfileService
import com.elmistr.backend.services.TeacherReviewService
import com.elmistr.backend.services.TeachingGroupService
import com.elmistr.backend.services.UserService
import com.elmistr.backend.services.stores.StoreProduct
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import javax.imageio.ImageIO
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.core.io.ByteArrayResource
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate

@ConfigurationProperties("app.test-data")
data class TestDataProperties(val password: String = "")

/**
 * Teachers in every stage of approval, and users with children, to try the dashboard and apps with. Runs once, and
 * only when TEST_DATA_PASSWORD is set, which becomes the password of them all. Never set it in production.
 *
 * Emails are on example.com and phone numbers are from a range reserved for films, so nothing can reach a real person.
 */
@Component
@ConditionalOnExpression("!'\${app.test-data.password:}'.isBlank()")
class TestDataInitializer(
	private val properties: TestDataProperties,
	private val users: UserRepository,
	private val userService: UserService,
	private val profiles: TeacherProfileService,
	private val placesAndPrices: PlacesAndPricesService,
	private val reviews: TeacherReviewService,
	private val children: ChildService,
	private val centers: CenterRepository,
	private val centerMedia: CenterMediaService,
	private val centerPictures: CenterMediaRepository,
	private val centerService: CenterService,
	private val childRepository: ChildRepository,
	private val memberships: MembershipService,
	private val seasonRepository: SeasonRepository,
	private val groupRepository: TeachingGroupRepository,
	private val seasons: SeasonService,
	private val groups: TeachingGroupService,
	private val groupStudents: GroupStudentService,
	private val sessionRepository: GroupSessionRepository,
	private val centerSeasons: CenterSeasonService,
	private val slotService: SlotService,
	private val bookings: BookingService,
	private val bookingRepository: BookingRepository,
	private val paymentRepository: PaymentRepository,
	private val plans: PlanService,
	private val payouts: PayoutService,
	private val teacherPlans: TeacherPlanRepository,
	private val storePurchases: StorePurchaseRepository,
	private val planPayments: PlanPaymentRepository,
	private val payoutAccounts: PayoutAccountRepository,
	private val transaction: TransactionTemplate,
) : ApplicationRunner {
	private val log = LoggerFactory.getLogger(javaClass)
	private var lastPhone = 100

	override fun run(args: ApplicationArguments) {
		people()
		// Separate, so it sees every group that is already there.
		if (users.findAllByPhone(BUSY_PHONE).isEmpty()) {
			transaction.executeWithoutResult { manySlots() }
			log.info("Created the test groups with many slots")
		}
		val desk = users.findByEmail("center1@example.com")?.takeIf { it.managedCenterId != null }
		if (desk != null && seasonRepository.findByCenterIdOrderByStartDateDesc(checkNotNull(desk.managedCenterId)).isEmpty()) {
			centerSeason(desk)
			log.info("Created the test season of a center")
		}
		val secondDesk = users.findByEmail("center2@example.com")?.takeIf { it.managedCenterId != null }
		if (secondDesk != null && seasonRepository.findByCenterIdOrderByStartDateDesc(checkNotNull(secondDesk.managedCenterId)).isEmpty()) {
			secondCenterSeason(secondDesk)
			desk?.let(::freeSlots)
			log.info("Created the test season of the second center, and free slots")
		}
		if (sessionRepository.count() == 0L) {
			transaction.executeWithoutResult { heldSessions() }
			log.info("Created the test sessions with attendance")
		}
		if (bookingRepository.count() == 0L) {
			bookings()
			log.info("Created the test bookings, payments and plans")
		}
		if (payoutAccounts.count() == 0L) {
			payoutAccounts()
			log.info("Created the test payout accounts")
		}
		if (storePurchases.count() == 0L) {
			storePurchases()
			log.info("Created the test store purchases")
		}
		expiredPlans()
		transaction.executeWithoutResult { homeLocations() }
	}

	/** So that the first teachers are found near Cairo. Only while none has one, because someone may have changed them. */
	private fun homeLocations() {
		val homes = mapOf(1 to (30.0444 to 31.2156), 2 to (30.0561 to 31.3300), 3 to (30.0600 to 31.3255), 9 to (30.0660 to 31.3410))
			.mapNotNull { (number, at) -> users.findByEmail("teacher$number@example.com")?.let { it.teachingPlaces.filter { place -> place.place.isHome } to at } }
		if (homes.any { (places) -> places.any { it.lat != null } }) return
		for ((places, at) in homes) for (place in places) {
			place.lat = at.first
			place.lng = at.second
		}
		log.info("Added the locations of the test teachers")
	}

	private fun people() {
		val first = users.findByEmail(FIRST_EMAIL) == null
		val learning = users.findByEmail(LEARNING_EMAIL) == null
		val desk = users.findByEmail("center1@example.com") == null
		val secondDesk = users.findByEmail("center2@example.com") == null
		val teaching = users.findAllByPhone(INVITED_PHONE).isEmpty()
		if (!first && !learning && !desk && !secondDesk && !teaching) return
		// All or nothing, so a failure can simply be tried again.
		transaction.executeWithoutResult {
			if (first) {
				teachers()
				users()
			}
			if (learning) learning()
			if (desk) centerAccount("Salma", "Fouad", "center1", "Nile Learning Center", phone = 130)
			if (secondDesk) centerAccount("Karim", "Nabil", "center2", "سنتر النور", phone = 131)
			if (teaching) teaching()
		}
		log.info("Created the test data")
	}

	private fun teachers() {
		val nile = center("Nile Learning Center", "12 Tahrir Street, Dokki, Giza", 30.0385, 31.2118)
		val center = PlaceRequest(TeachingPlace.CENTER, setOf(nile), null, null)
		val studentHome = PlaceRequest(TeachingPlace.STUDENT_HOME, null, null, 10)
		val ownHome = PlaceRequest(TeachingPlace.TEACHER_HOME, null, "8 El Nasr Road, Nasr City, Cairo", null)

		teacher("Hala", "Mostafa", "teacher1", setOf("MATH", "PHYSICS"), listOf("PREP_1", "PREP_2", "PREP_3"), 12,
			"I explain maths and physics step by step, with a short test every week.", listOf(center, studentHome), 180, Stage.APPROVED)
		teacher("طارق", "فؤاد", "teacher2", setOf("ARABIC", "SOCIAL_STUDIES"), listOf("PRIMARY_4", "PRIMARY_5", "PRIMARY_6"), 20,
			"معلم لغة عربية ودراسات اجتماعية. أهتم بالقراءة والإملاء والتعبير.", listOf(ownHome), 120, Stage.APPROVED)
		// Has a new certificate for an admin to check, and is not taking new students.
		teacher("Dina", "Rashad", "teacher3", setOf("ENGLISH", "FRENCH"), listOf("SEC_1", "SEC_2", "SEC_3"), 7,
			"Languages for secondary school, with speaking practice in every session.", listOf(center, ownHome), 250, Stage.NEW_CERTIFICATE)
		teacher("Sherif", "Galal", "teacher4", setOf("CHEMISTRY", "SCIENCE"), listOf("PREP_3", "SEC_1"), 4,
			"Chemistry with simple experiments you can do at home.", listOf(studentHome), 200, Stage.WAITING)
		teacher("ريهام", "منصور", "teacher5", setOf("MATH"), listOf("PRIMARY_4", "PRIMARY_5"), 3,
			"أبسّط الرياضيات للمرحلة الابتدائية.", listOf(center), 100, Stage.WAITING)
		teacher("Amr", "Lotfy", "teacher6", setOf("PHYSICS"), listOf("SEC_3"), 9,
			"Final-year physics revision.", listOf(center), 300, Stage.REJECTED)
		teacher("Yara", "Fathy", "teacher7", setOf("SCIENCE", "ENGLISH"), emptyList(), null, null, emptyList(), 0, Stage.JUST_SIGNED_UP)
		teacher("Wael", "Zaki", "teacher8", setOf("OTHER"), listOf("PREP_1"), 1,
			"Computer studies.", listOf(ownHome), 90, Stage.SUSPENDED)
	}

	private fun users() {
		user("Nadia", "Kamel", "parent1", Relation.MOTHER) {
			child("Ziad", "Hassan", "PREP_3", SchoolType.LANGUAGES, "Nile Language School")
			child("Malak", "Hassan", "PRIMARY_5", SchoolType.LANGUAGES, "Nile Language School")
		}
		user("خالد", "عبد الله", "parent2", Relation.FATHER) {
			child("يوسف", "خالد", "PRIMARY_6", SchoolType.ARABIC, "مدرسة النور الابتدائية")
			child("سلمى", "خالد", "SEC_1", SchoolType.AZHAR, "معهد الأزهر الثانوي")
			child("حمزة", "خالد", "PREP_1", SchoolType.ARABIC, null)
		}
		user("Mervat", "Selim", "parent3", Relation.GUARDIAN) {
			child("Adam", "Selim", "SEC_3", SchoolType.INTERNATIONAL, "Cairo International School")
		}
		user("Hossam", "Badr", "parent4", Relation.FATHER) {
			child("Lina", "Badr", "PREP_2", SchoolType.INTERNATIONAL, null)
			child("Fares", "Badr", "PRIMARY_4", SchoolType.INTERNATIONAL, "Cairo International School")
		}
		// Has not added anyone yet.
		user("Eman", "Shawky", "parent5", null) {}
	}

	/**
	 * Centers with a location and pictures, a teacher who teaches everywhere, and who learns with whom. Separate, because
	 * databases with the older test data get this too. Someone may have changed that data, so anything missing is skipped.
	 */
	private fun learning() {
		lastPhone = 120
		val nile = center("Nile Learning Center", "12 Tahrir Street, Dokki, Giza", 30.0385, 31.2118)
		val nour = center("سنتر النور", "45 شارع عباس العقاد، مدينة نصر، القاهرة", 30.0626, 31.3379)
		teacher("Nour", "Samir", "teacher9", setOf("MATH", "ENGLISH"), listOf("PREP_3", "SEC_1"), 6,
			"At a center, at your home or online: choose what suits you.",
			listOf(
				PlaceRequest(TeachingPlace.CENTER, setOf(nile, nour), null, null),
				PlaceRequest(TeachingPlace.STUDENT_HOME, null, null, 15),
				PlaceRequest(TeachingPlace.OTHER, null, "Online, by video call", null),
			), 160, Stage.APPROVED)
		activeTeacher(1)?.let { centerService.addTeacher(it, nour, it) }

		user("Mostafa", "Adly", "student1", null) {
			grade = "SEC_3"
			join(StudentKind.USER, requireId(), listOf(1, 3, 9), listOf(nile))
		}
		childJoins("parent1", "Ziad", listOf(1, 9), listOf(nile, nour))
		childJoins("parent1", "Malak", listOf(2), emptyList())
		childJoins("parent2", "يوسف", listOf(2), listOf(nour))
		childJoins("parent3", "Adam", listOf(1, 3), listOf(nile))
	}

	/**
	 * Seasons with groups: one that has ended, those going on now, and one that is still empty. Some students were added by
	 * their teacher, so their parents are invited but have not signed up. Dates are around the day this runs.
	 */
	private fun teaching() {
		val today = Season.today()
		val nile = centers.findAll().find { it.name == "Nile Learning Center" }
		val nour = centers.findAll().find { it.name == "سنتر النور" }
		val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))

		season(1, today.minusMonths(3), today.plusMonths(5)) {
			group("Prep 3 A", "PREP_3", TeachingPlace.CENTER, nile, 12, weekly(DayOfWeek.SATURDAY, 17), weekly(DayOfWeek.TUESDAY, 17)) {
				assign("parent1", "Ziad", BookingLength.TERM, paid = true)
				invite("Omar", "Sayed", INVITED_PHONE, BookingLength.ONE_SESSION, paid = false)
				invite("Habiba", "Nasser", "+447700900141", BookingLength.FULL_YEAR, paid = true)
			}
			group("Prep 2 B", "PREP_2", TeachingPlace.CENTER, nour, 10, weekly(DayOfWeek.SUNDAY, 16), once(nextMonday, 16)) {
				invite("Kenzy", "Tamer", "+447700900142", BookingLength.SEVERAL_SESSIONS, paid = false)
			}
			group("Private", "PREP_1", TeachingPlace.STUDENT_HOME, null, 1, weekly(DayOfWeek.WEDNESDAY, 19, 60)) {}
		}
		ended(1, today.minusMonths(15), today.minusMonths(6), "Prep 2 A", "PREP_2", nile, "parent1", "Ziad")

		season(2, today.minusMonths(2), today.plusMonths(6)) {
			group("خامسة ابتدائي", "PRIMARY_5", TeachingPlace.TEACHER_HOME, null, 6, weekly(DayOfWeek.SUNDAY, 15)) {
				assign("parent1", "Malak", BookingLength.ONE_SESSION, paid = false)
			}
			group("سادسة ابتدائي", "PRIMARY_6", TeachingPlace.TEACHER_HOME, null, 6, weekly(DayOfWeek.MONDAY, 15), weekly(DayOfWeek.THURSDAY, 15)) {
				assign("parent2", "يوسف", BookingLength.TERM, paid = true)
			}
		}

		season(3, today.minusMonths(1), today.plusMonths(7)) {
			group("Secondary 3 English", "SEC_3", TeachingPlace.CENTER, nile, 20, weekly(DayOfWeek.FRIDAY, 18, 120)) {
				assign("parent3", "Adam", BookingLength.FULL_YEAR, paid = true)
				assign("student1", null, BookingLength.ONE_SESSION, paid = false)
			}
		}

		// Ziad is also in a group of teacher 1: a student can be in one of each teacher.
		season(9, today.minusMonths(3), today.plusMonths(5)) {
			group("Prep 3 Maths", "PREP_3", TeachingPlace.CENTER, nour, 15, weekly(DayOfWeek.MONDAY, 18)) {
				assign("parent1", "Ziad", BookingLength.SEVERAL_SESSIONS, paid = false)
			}
			group("Online Secondary 1", "SEC_1", TeachingPlace.OTHER, null, 8, weekly(DayOfWeek.THURSDAY, 20, 60)) {
				invite("Mariam", "Ashraf", "+447700900143", BookingLength.ONE_SESSION, paid = false)
			}
		}
		if (hasSeason(9)) seasons.create(checkNotNull(activeTeacher(9)), CreateSeasonRequest(today.plusMonths(6), today.plusMonths(14)))
	}

	/** Groups with many slots, added to the seasons going on now. What is already there stays as it is. */
	private fun manySlots() {
		val nile = centers.findAll().find { it.name == "Nile Learning Center" }
		val nour = centers.findAll().find { it.name == "سنتر النور" }
		val nextFriday = Season.today().with(TemporalAdjusters.next(DayOfWeek.FRIDAY))

		addTo(1) {
			val twiceADay = DayOfWeek.entries.flatMap { listOf(weekly(it, 10), weekly(it, 13)) }
			group("Prep 3 Intensive", "PREP_3", TeachingPlace.CENTER, nile, 25, *twiceADay.toTypedArray()) {
				invite("Laila", "Hazem", BUSY_PHONE, BookingLength.TERM, paid = true)
			}
			group("Prep 1 A", "PREP_1", TeachingPlace.CENTER, nour, 15,
				weekly(DayOfWeek.SATURDAY, 20, 60), weekly(DayOfWeek.MONDAY, 20, 60), weekly(DayOfWeek.WEDNESDAY, 20, 60), weekly(DayOfWeek.THURSDAY, 18, 120)) {}
			group("Prep 2 Exam revision", "PREP_2", TeachingPlace.CENTER, nile, 30, *Array(8) { once(nextFriday.plusWeeks(it.toLong()), 18) }) {
				invite("Seif", "Magdy", "+447700900145", BookingLength.SEVERAL_SESSIONS, paid = false)
			}
		}
		addTo(2) {
			group("رابعة ابتدائي", "PRIMARY_4", TeachingPlace.TEACHER_HOME, null, 6,
				weekly(DayOfWeek.SATURDAY, 10, 60), weekly(DayOfWeek.SUNDAY, 17), weekly(DayOfWeek.TUESDAY, 15), weekly(DayOfWeek.WEDNESDAY, 15), weekly(DayOfWeek.THURSDAY, 17, 120)) {}
		}
		addTo(3) {
			group("Secondary 1 English", "SEC_1", TeachingPlace.CENTER, nile, 18,
				weekly(DayOfWeek.SATURDAY, 16), weekly(DayOfWeek.MONDAY, 16), weekly(DayOfWeek.WEDNESDAY, 16), weekly(DayOfWeek.THURSDAY, 16)) {}
			group("Secondary 2 French", "SEC_2", TeachingPlace.TEACHER_HOME, null, 5, weekly(DayOfWeek.SUNDAY, 19, 60), weekly(DayOfWeek.TUESDAY, 19, 60)) {}
		}
		addTo(9) {
			group("Secondary 1 Maths", "SEC_1", TeachingPlace.CENTER, nour, 20,
				weekly(DayOfWeek.SATURDAY, 9), weekly(DayOfWeek.SATURDAY, 11), weekly(DayOfWeek.SUNDAY, 18), weekly(DayOfWeek.TUESDAY, 18),
				weekly(DayOfWeek.WEDNESDAY, 18), weekly(DayOfWeek.FRIDAY, 14, 120)) {}
		}
	}

	/** The lessons of the last two weeks in the groups with students. Saved directly, because a teacher can only start one of today. */
	private fun heldSessions() {
		val today = Season.today()
		var turn = 0
		for (teacherId in listOf(1, 2, 3, 9).mapNotNull(::activeTeacher)) {
			val taught = groupRepository.findOfTeacherBetween(teacherId, today, today).filter { it.students.isNotEmpty() }
			for (daysAgo in 14L downTo 1L) for (group in taught) {
				val date = today.minusDays(daysAgo)
				if (date < group.season.startDate) continue
				val price = groups.priceOf(group)
				for (slot in group.slots.filter { it.onlyOn == date || (it.onlyOn == null && it.weekday == date.dayOfWeek) }) {
					val start = date.atTime(slot.startMinute / 60, slot.startMinute % 60).atZone(ZoneId.of("Africa/Cairo")).toInstant()
					val session = GroupSession(group, date, slot.startMinute, slot.minutes, start, endedAt = start.plusSeconds(slot.minutes * 60L))
					for (seat in group.students) {
						val student = session.add(seat, seat.toResponse(price).pricePerSession)
						turn++
						student.attendance = if (turn % 7 == 0) Attendance.ABSENT else if (turn % 5 == 0) Attendance.LATE else Attendance.PRESENT
						if (turn % 14 == 0) student.note = "Ill, the parent called"
						if (student.attendance != Attendance.ABSENT) {
							student.mark = 5 + turn % 6
							student.behavior = if (turn % 11 == 0) Behavior.NEEDS_CARE else if (turn % 3 == 0) Behavior.GOOD else Behavior.GREAT
							if (turn % 4 == 0) student.parentNote = "Worked well today. Please practice the steps at home."
						}
					}
					session.quizTitle = "Short quiz"
					session.topic = "Revision of the last lesson"
					session.homework = "Workbook, the next two pages"
					session.homeworkDue = date.plusDays(7)
					session.reportSentAt = session.endedAt
					sessionRepository.save(session)
				}
			}
		}
	}

	/** One of each kind that an admin can see: requests, payments that are paid, due and late, a refund, and plans of teachers. */
	private fun bookings() {
		fun teacherId(number: Int) = transaction.execute { activeTeacher(number) }
		fun childId(mailbox: String, name: String) = users.findByEmail("$mailbox@example.com")?.let { findChild(it, name) }?.requireId()
		fun groupId(teacherId: UUID, name: String) = transaction.execute { groupRepository.findOwnOpen(teacherId, Season.today()).find { it.name == name }?.requireId() }

		fun assigned(teacher: Int, group: String, mailbox: String, child: String, length: BookingLength, after: (UUID, BookingDetailsResponse) -> Unit) = attempt("a booking of $child") {
			val teacherId = teacherId(teacher) ?: return@attempt
			val id = childId(mailbox, child) ?: return@attempt
			val sessions = if (length == BookingLength.SEVERAL_SESSIONS) 8 else null
			after(teacherId, bookings.assign(teacherId, groupId(teacherId, group) ?: return@attempt, StudentKind.CHILD, id, AssignBookingRequest(length, sessions)))
		}
		val payFirst = { teacherId: UUID, made: BookingDetailsResponse -> bookings.markPaid(teacherId, made.payments.first().id); Unit }
		assigned(1, "Prep 3 A", "parent1", "Ziad", BookingLength.TERM, payFirst)
		assigned(2, "سادسة ابتدائي", "parent2", "يوسف", BookingLength.TERM, payFirst)
		assigned(2, "خامسة ابتدائي", "parent1", "Malak", BookingLength.SEVERAL_SESSIONS) { _, _ -> }
		assigned(3, "Secondary 3 English", "parent3", "Adam", BookingLength.FULL_YEAR) { _, made ->
			val payment = paymentRepository.findById(made.payments.first().id).orElseThrow()
			payment.dueDate = Season.today().minusDays(3)
			paymentRepository.save(payment)
		}

		fun asked(teacher: Int, group: String, mailbox: String, child: String, length: BookingLength, note: String?, after: (UUID, UUID) -> Unit) = attempt("a request for $child") {
			val teacherId = teacherId(teacher) ?: return@attempt
			val parentId = users.findByEmail("$mailbox@example.com")?.requireId() ?: return@attempt
			val request = BookingRequest(teacherId, childId(mailbox, child) ?: return@attempt, groupId(teacherId, group) ?: return@attempt, null, null, length, null, note)
			after(teacherId, bookings.request(parentId, request).booking.id)
		}
		// Longer than a real request, so there is something to look at for a while.
		val wait = { _: UUID, id: UUID ->
			val booking = bookingRepository.findById(id).orElseThrow()
			booking.answerBy = Season.startOf(Season.today().plusDays(60))
			bookingRepository.save(booking)
			Unit
		}
		asked(9, "Secondary 1 Maths", "parent2", "سلمى", BookingLength.TERM, "She needs help with algebra.", wait)
		asked(1, "Prep 1 A", "parent2", "حمزة", BookingLength.ONE_SESSION, null, wait)
		asked(1, "Prep 2 B", "parent4", "Lina", BookingLength.TERM, null) { teacherId, id ->
			bookings.decline(teacherId, id, DeclineBookingRequest(DeclineReason.FULL, "The group is full this month.", null))
		}
		asked(2, "رابعة ابتدائي", "parent4", "Fares", BookingLength.TERM, null) { teacherId, id ->
			payFirst(teacherId, bookings.accept(teacherId, id, null))
			bookings.end(teacherId, id)
		}

		for ((teacher, plan) in listOf(1 to GivePlanRequest(PlanCode.PLUS, PlanPeriod.SEASON), 2 to GivePlanRequest(PlanCode.START, PlanPeriod.MONTH))) {
			val id = teacherId(teacher) ?: continue
			if (plans.details(id).history.isEmpty()) attempt("the plan of teacher $teacher") { plans.give(id, plan) }
		}
	}

	/** Made up, as if they were bought in the stores: a month that renews, and a season that could not be started. */
	private fun storePurchases() {
		fun buy(teacher: Int, store: StoreType, product: StoreProduct, amount: Int, order: String) = attempt("the store purchase of teacher $teacher") {
			transaction.executeWithoutResult {
				val id = activeTeacher(teacher) ?: return@executeWithoutResult
				users.findLockedById(id)
				val now = Instant.now().truncatedTo(ChronoUnit.SECONDS)
				val expires = if (product.period == PlanPeriod.MONTH) now.plus(30, ChronoUnit.DAYS) else null
				val purchase = storePurchases.save(StorePurchase(id, store, "test-$order", product.id, product.plan, product.period, StorePurchaseStatus.PAID, now))
				purchase.isTest = true
				purchase.expiresAt = expires
				if (expires != null) purchase.teacherPlanId = plans.startPaid(id, product, Season.dayOf(expires), emptySet())?.id
				purchase.renews = purchase.teacherPlanId != null
				purchase.needsReview = purchase.teacherPlanId == null
				// So that no store is asked about them.
				purchase.finished = true
				storePurchases.flush()
				planPayments.save(PlanPayment(purchase.requireId(), id, store, order, product.plan, product.period, BigDecimal(amount), "EGP", now))
			}
		}
		buy(3, StoreType.GOOGLE_PLAY, StoreProduct(PlanCode.START, PlanPeriod.MONTH), 149, "TEST-0001")
		buy(9, StoreType.APP_STORE, StoreProduct(PlanCode.PLUS, PlanPeriod.SEASON, PlanCode.START), 800, "TEST-0002")
	}

	/**
	 * Teachers whose plans have ended: each plan, for a month and for a season, in the days to renew and after them. Those without
	 * a season cannot renew a plan for a season. Each is made when missing, so that more can be added here later.
	 */
	private fun expiredPlans() {
		val today = Season.today()
		fun month(plan: PlanCode, price: Int, daysAgo: Long): (UUID) -> TeacherPlan = { id ->
			val end = today.minusDays(daysAgo)
			TeacherPlan(id, plan, PlanPeriod.MONTH, price, end.plusDays(1).minusMonths(1), end)
		}
		fun season(plan: PlanCode, price: Int, daysAgo: Long): (UUID) -> TeacherPlan = { id ->
			val end = today.minusDays(daysAgo)
			TeacherPlan(id, plan, PlanPeriod.SEASON, price, end.minusMonths(4), end)
		}
		fun expired(number: Int, first: String, last: String, subject: String, about: String, vararg had: (UUID) -> TeacherPlan, hasSeason: Boolean = false) {
			val mailbox = "teacher$number"
			if (users.findByEmail("$mailbox@example.com") != null) return
			transaction.executeWithoutResult {
				lastPhone = 140 + number
				teacher(first, last, mailbox, setOf(subject), listOf("PREP_1", "PREP_2"), 5, about, listOf(PlaceRequest(TeachingPlace.STUDENT_HOME, null, null, 10)), 150, Stage.APPROVED)
				val id = checkNotNull(users.findByEmail("$mailbox@example.com")).requireId()
				had.forEach { teacherPlans.saveAndFlush(it(id)) }
				if (hasSeason) seasons.create(id, CreateSeasonRequest(today.minusDays(1), today.plusMonths(5)))
			}
			log.info("Created the test teacher {} with an expired plan", number)
		}
		expired(10, "Mona", "Adel", "SCIENCE", "Science with pictures and short videos.", month(PlanCode.START, 149, 3))
		expired(11, "Hany", "Ramzy", "MATH", "Maths for the first years of prep school.", month(PlanCode.PLUS, 249, 20))
		expired(12, "سامح", "عادل", "ARABIC", "نحو وقراءة للمرحلة الإعدادية.", season(PlanCode.START, 1190, 40))
		expired(13, "Laila", "Hamed", "ENGLISH", "English with stories and games.", season(PlanCode.PLUS, 1990, 2), hasSeason = true)
		expired(14, "Omar", "Fahmy", "PHYSICS", "Physics from everyday life.", month(PlanCode.PRO, 449, 1))
		expired(15, "نهى", "سليم", "SOCIAL_STUDIES", "تاريخ وجغرافيا بالخرائط.", season(PlanCode.PRO, 3590, 30), hasSeason = true)
		expired(16, "Ramy", "Shaker", "CHEMISTRY", "Chemistry made simple.", month(PlanCode.MAX, 799, 6))
		expired(17, "Farida", "Nagy", "FRENCH", "French for beginners.", season(PlanCode.MAX, 6390, 60))
		// Moved to a bigger plan each month.
		expired(18, "Youssef", "Amin", "MATH", "Extra maths practice every week.", month(PlanCode.START, 149, 66), month(PlanCode.PLUS, 249, 35), month(PlanCode.PRO, 449, 4))
		expired(20, "Salma", "Refaat", "MATH", "Short lessons and many exercises.", month(PlanCode.START, 149, 5))
		expired(21, "Tamer", "Hosny", "ENGLISH", "Grammar and conversation.", month(PlanCode.PLUS, 249, 2))
		expired(22, "منى", "زكي", "SCIENCE", "علوم للصفين الأول والثاني الإعدادي.", season(PlanCode.PLUS, 1990, 45), hasSeason = true)
		expired(23, "Bassem", "Louis", "PHYSICS", "Physics problems, from easy to hard.", month(PlanCode.PRO, 449, 25))
		expired(24, "Dalia", "Mounir", "FRENCH", "French songs, reading and writing.", season(PlanCode.PRO, 3590, 3), hasSeason = true)
		expired(25, "Sameh", "Naguib", "CHEMISTRY", "Clear notes for each lesson.", month(PlanCode.MAX, 799, 15))
		expired(26, "رانيا", "فريد", "ARABIC", "لغة عربية بطريقة سهلة.", season(PlanCode.MAX, 6390, 5), hasSeason = true)
		expired(27, "Karim", "Sobhy", "SOCIAL_STUDIES", "History as a story.", season(PlanCode.START, 1190, 10), hasSeason = true)
		// Ended before its last day.
		expired(19, "هبة", "كمال", "SCIENCE", "علوم بتجارب بسيطة.", { id ->
			TeacherPlan(id, PlanCode.START, PlanPeriod.MONTH, 149, today.minusDays(10), today.minusDays(10).plusMonths(1).minusDays(1)).apply { stoppedAt = Season.startOf(today.minusDays(2)) }
		})
	}

	/** Made up. None is approved, because the payment company does not know them. */
	private fun payoutAccounts() {
		fun send(teacher: Int, kind: PayoutKind, number: String, name: String, after: (UUID) -> Unit = {}) = attempt("the payout account of teacher $teacher") {
			val id = transaction.execute { activeTeacher(teacher) } ?: return@attempt
			payouts.send(id, PayoutAccountRequest(kind, number, name))
			after(id)
		}
		send(1, PayoutKind.WALLET, "01000000001", "Hala Mostafa")
		send(2, PayoutKind.BANK, "EG380019000500000000263180002", "طارق فؤاد")
		send(3, PayoutKind.WALLET, "01000000003", "D. Rashad") { payouts.check(it, CheckPayoutAccountRequest(false, null, "Please write the full name, as it is on your national ID.")) }
	}

	private fun centerSeason(desk: User) {
		val today = Season.today()
		CenterPlan(desk, today.minusMonths(2), today.plusMonths(6)).apply {
			group(9, "Nile Prep 3 Maths", "PREP_3", 12, DayOfWeek.SUNDAY, DayOfWeek.WEDNESDAY, students = listOf("parent1" to "Ziad"))
			group(3, "Nile Secondary 3 Speaking", "SEC_3", 12, DayOfWeek.TUESDAY, students = listOf("parent3" to "Adam", "student1" to null))
		}
		addFreeSlots(1, weekly(DayOfWeek.SUNDAY, 8), weekly(DayOfWeek.THURSDAY, 8))
	}

	private fun secondCenterSeason(desk: User) {
		val today = Season.today()
		CenterPlan(desk, today.minusMonths(1), today.plusMonths(8)).apply {
			group(9, "Nour Prep 3 Maths", "PREP_3", 12, DayOfWeek.MONDAY, DayOfWeek.THURSDAY, students = listOf("parent1" to "Ziad"))
			group(1, "Nour Prep 1 Physics", "PREP_1", 12, DayOfWeek.MONDAY, students = emptyList())
			// Two at the same time, for two teachers.
			free(weekly(DayOfWeek.TUESDAY, 12, 60), weekly(DayOfWeek.TUESDAY, 12, 60), weekly(DayOfWeek.SATURDAY, 13), once(today.plusDays(10), 15))
		}
	}

	/** To make groups with, in the season of the first center and in those of teachers. */
	private fun freeSlots(desk: User) {
		val today = Season.today()
		val centerId = checkNotNull(desk.managedCenterId)
		seasonRepository.findByCenterIdOrderByStartDateDesc(centerId).find { today in it.startDate..it.endDate }?.let { season ->
			attempt("the free slots of a center") {
				val slots = listOf(weekly(DayOfWeek.SATURDAY, 12, 60), weekly(DayOfWeek.MONDAY, 12, 60), weekly(DayOfWeek.FRIDAY, 16), once(today.plusDays(7), 21, 60))
				centerSeasons.addSlots(centerId, season.requireId(), CreateSlotsRequest(slots))
			}
		}
		addFreeSlots(2, weekly(DayOfWeek.FRIDAY, 15), weekly(DayOfWeek.MONDAY, 18))
		addFreeSlots(3, weekly(DayOfWeek.SATURDAY, 10), weekly(DayOfWeek.WEDNESDAY, 10), once(today.plusDays(7), 8, 60))
		addFreeSlots(9, weekly(DayOfWeek.FRIDAY, 10), weekly(DayOfWeek.SUNDAY, 9))
	}

	private fun addFreeSlots(teacher: Int, vararg slots: SlotRequest) {
		val today = Season.today()
		val teacherId = transaction.execute { activeTeacher(teacher) } ?: return
		val own = seasonRepository.findByTeacherIdOrderByStartDateDesc(teacherId).find { today in it.startDate..it.endDate } ?: return
		attempt("the free slots of teacher $teacher") { slotService.add(teacherId, own.requireId(), CreateSlotsRequest(slots.toList())) }
	}

	/** Each part is saved on its own: someone may have changed the data, so one that no longer fits is skipped. */
	private fun attempt(part: String, save: () -> Unit) {
		try {
			save()
		} catch (e: ApiException) {
			log.info("Skipped {}: {}", part, e.code)
		}
	}

	/** A new season of the center that [desk] signs in for. */
	private inner class CenterPlan(private val desk: User, start: LocalDate, end: LocalDate) {
		private val centerId = checkNotNull(desk.managedCenterId)
		private val season = centerSeasons.create(centerId, CreateSeasonRequest(start, end)).id

		fun free(vararg slots: SlotRequest) = attempt("the free slots of a center") { add(slots.toList()) }

		/** Its slots come first, as in the dashboard. */
		fun group(teacher: Int, name: String, grade: String, hour: Int, vararg days: DayOfWeek, students: List<Pair<String, String?>>) {
			val teacherId = transaction.execute { activeTeacher(teacher) } ?: return
			attempt(name) {
				val request = CreateCenterGroupRequest(teacherId, name, grade, 20, add(days.map { weekly(it, hour, 60) }))
				val group = centerSeasons.createGroup(centerId, season, request).id
				val chosen = students.mapNotNull { (mailbox, childName) ->
					val user = users.findByEmail("$mailbox@example.com") ?: return@mapNotNull null
					if (childName == null) StudentReference(StudentKind.USER, user.requireId())
					else findChild(user, childName)?.let { StudentReference(StudentKind.CHILD, it.requireId()) }
				}
				centerSeasons.replaceStudents(desk.requireId(), centerId, group, GroupStudentsRequest(chosen))
			}
		}

		private fun add(slots: List<SlotRequest>) = centerSeasons.addSlots(centerId, season, CreateSlotsRequest(slots)).map { it.id }.toSet()
	}

	private fun addTo(teacher: Int, groups: SeasonPlan.() -> Unit) {
		val id = activeTeacher(teacher) ?: return
		val today = Season.today()
		val now = seasonRepository.findByTeacherIdOrderByStartDateDesc(id).find { today in it.startDate..it.endDate } ?: return
		SeasonPlan(id, now.requireId()).groups()
	}

	private fun hasSeason(number: Int) = activeTeacher(number)?.let { seasonRepository.findByTeacherIdOrderByStartDateDesc(it).size == 1 } == true

	/** Skipped for a teacher who already has seasons, so nothing that someone made is touched. */
	private fun season(teacher: Int, start: LocalDate, end: LocalDate, groups: SeasonPlan.() -> Unit) {
		val id = activeTeacher(teacher) ?: return
		if (seasonRepository.findByTeacherIdOrderByStartDateDesc(id).isNotEmpty()) return
		SeasonPlan(id, seasons.create(id, CreateSeasonRequest(start, end)).id).groups()
	}

	private inner class SeasonPlan(val teacherId: UUID, val seasonId: UUID) {
		/** Skipped when it is already there, or the teacher no longer teaches this grade or at this place. Slots that no longer fit are left out. */
		fun group(name: String, grade: String, place: TeachingPlace, center: Center?, seats: Int, vararg slots: SlotRequest, students: GroupPlan.() -> Unit) {
			val teacher = users.findById(teacherId).orElseThrow()
			val centerFits = place != TeachingPlace.CENTER || (center != null && teacher.centers.any { it.id == center.id })
			if (grade !in teacher.grades || teacher.teachingPlaces.none { it.place == place } || !centerFits) return
			val season = seasonRepository.findById(seasonId).orElseThrow()
			val taken = slotService.of(season).keys
			val free = slots.filter { slot ->
				val wanted = GroupSlot(season, slot.day ?: checkNotNull(slot.date).dayOfWeek, slot.date, slot.startTime.hour * 60, slot.minutes)
				taken.none(wanted::overlaps) && (slot.date == null || slot.date in season.startDate..season.endDate)
			}
			if (free.isEmpty() || season.groups.any { it.name == name }) return
			val request = CreateGroupRequest(name, grade, place, center?.id, seats, slotService.add(teacherId, seasonId, CreateSlotsRequest(free)).map { it.id }.toSet())
			GroupPlan(teacherId, groups.create(teacherId, seasonId, request).id, grade).students()
		}
	}

	private inner class GroupPlan(val teacherId: UUID, val groupId: UUID, val grade: String) {
		private val chosen = mutableListOf<StudentReference>()

		/** The child with this name, or the user when it is null. Skipped unless they learn with the teacher in this grade. */
		fun assign(mailbox: String, childName: String?, paysFor: BookingLength, paid: Boolean) {
			val user = users.findByEmail("$mailbox@example.com") ?: return
			val child = if (childName == null) null else findChild(user, childName) ?: return
			val student: Student = child ?: user
			if (student.teachers.none { it.id == teacherId } || (if (child == null) user.grade else child.grade) != grade) return
			val reference = StudentReference(if (child == null) StudentKind.USER else StudentKind.CHILD, child?.requireId() ?: user.requireId())
			chosen += reference
			groupStudents.replace(teacherId, groupId, GroupStudentsRequest(chosen.toList()))
			groupStudents.update(teacherId, groupId, reference.kind, reference.id, UpdateGroupStudentRequest(paysFor, paid))
		}

		/** Call after [assign], which leaves only those it added. */
		fun invite(firstName: String, lastName: String, phone: String, paysFor: BookingLength, paid: Boolean) {
			if (users.findAllByPhone(phone).isEmpty()) groupStudents.add(teacherId, groupId, NewStudentRequest(firstName, lastName, phone, paysFor, paid), "en")
		}
	}

	/** Saved directly, because a teacher cannot create a season in the past. */
	private fun ended(teacher: Int, start: LocalDate, end: LocalDate, name: String, grade: String, center: Center?, mailbox: String, childName: String) {
		val teacherId = activeTeacher(teacher) ?: return
		val child = users.findByEmail("$mailbox@example.com")?.let { findChild(it, childName) }
		if (center == null || child == null || seasonRepository.findByTeacherIdOrderByStartDateDesc(teacherId).any { it.startDate <= end }) return
		val season = seasonRepository.saveAndFlush(Season(teacherId, start, end))
		val group = TeachingGroup(season, users.findById(teacherId).orElseThrow(), name, grade, TeachingPlace.CENTER, center, seats = 12)
		group.slots += GroupSlot(season, DayOfWeek.SATURDAY, null, 17 * 60, 90)
		group.students += GroupStudent(group, null, child, BookingLength.FULL_YEAR, paidInCash = true)
		groupRepository.saveAndFlush(group)
	}

	private fun findChild(user: User, firstName: String) = childRepository.findByUserIdOrderById(user.requireId()).find { it.firstName == firstName }

	private fun weekly(day: DayOfWeek, hour: Int, minutes: Int = 90) = SlotRequest(day, null, LocalTime.of(hour, 0), minutes)
	private fun once(date: LocalDate, hour: Int, minutes: Int = 90) = SlotRequest(null, date, LocalTime.of(hour, 0), minutes)

	/** Someone who signs in for a center. */
	private fun centerAccount(firstName: String, lastName: String, mailbox: String, centerName: String, phone: Int) {
		val center = centers.findAll().find { it.name == centerName } ?: return
		lastPhone = phone
		account(firstName, lastName, mailbox, RoleName.CENTER, UserStatus.ACTIVE).managedCenterId = center.requireId()
	}

	/** [number] is the one in their email address. */
	private fun activeTeacher(number: Int): UUID? =
		users.findByEmail("teacher$number@example.com")?.takeIf { it.status == UserStatus.ACTIVE && RoleName.TEACHER in it.roleNames() }?.requireId()

	private fun childJoins(mailbox: String, firstName: String, teachers: List<Int>, centers: List<UUID>) {
		val user = users.findByEmail("$mailbox@example.com") ?: return
		val child = findChild(user, firstName) ?: return
		user.join(StudentKind.CHILD, child.requireId(), teachers, centers)
	}

	private fun User.join(kind: StudentKind, id: UUID, teachers: List<Int>, centers: List<UUID>) {
		for (teacher in teachers.mapNotNull(::activeTeacher)) memberships.addTeacher(requireId(), kind, id, teacher)
		for (center in centers) memberships.addCenter(requireId(), kind, id, center)
	}

	private fun center(name: String, address: String, lat: Double, lng: Double): UUID {
		val center = centers.findAll().find { it.name == name } ?: Center(name, address)
		if (center.lat == null) {
			center.lat = lat
			center.lng = lng
		}
		center.active = true
		val id = centers.saveAndFlush(center).requireId()
		if (centerPictures.countByCenterIdAndKind(id, CenterMediaKind.IMAGE) == 0L) {
			for (view in 0..1) building(seedOf(id) + view).let { centerMedia.upload(id, ByteArrayResource(it), it.size.toLong()) }
		}
		return id
	}

	/** Small, because it chooses a color. */
	private fun seedOf(id: UUID) = Math.floorMod(id.hashCode(), 1000)

	private fun building(seed: Int): ByteArray {
		val image = BufferedImage(960, 600, BufferedImage.TYPE_INT_RGB)
		image.createGraphics().apply {
			color = Color(0xDCEBFA)
			fillRect(0, 0, 960, 600)
			color = Color(0xC9CDD6)
			fillRect(0, 500, 960, 100)
			color = Color.getHSBColor((seed * 0.17f) % 1f, 0.45f, 0.75f)
			fillRect(230, 120, 500, 380)
			color = Color(0xF7F2D8)
			for (row in 0..2) for (column in 0..4) if (row < 2 || column != 2) fillRect(265 + column * 92, 155 + row * 115, 60, 70)
			color = Color.DARK_GRAY
			fillRect(445, 385, 70, 115)
			dispose()
		}
		return png(image)
	}

	private enum class Stage { JUST_SIGNED_UP, WAITING, REJECTED, APPROVED, NEW_CERTIFICATE, SUSPENDED }

	private fun teacher(
		firstName: String, lastName: String, mailbox: String, subjects: Set<String>, grades: List<String>, years: Int?, about: String?,
		places: List<PlaceRequest>, price: Int, stage: Stage,
	) {
		val user = account(firstName, lastName, mailbox, RoleName.TEACHER, UserStatus.PENDING_APPROVAL)
		val id = user.requireId()
		userService.updateSubjects(id, subjects)
		if (stage == Stage.JUST_SIGNED_UP) return

		profiles.update(id, UpdateTeacherProfileRequest(about, years, stage != Stage.NEW_CERTIFICATE, grades.toSet()))
		placesAndPrices.replace(id, PlacesAndPricesRequest(places, grades.flatMapIndexed { step, grade ->
			places.map {
				val one = price + step * 20 + if (it.place == TeachingPlace.STUDENT_HOME) 50 else 0
				PriceRequest(grade, it.place, one, one - 10, one - 20, one - 30)
			}
		}))
		for (kind in TeacherFileKind.entries) reviews.upload(id, kind, picture(kind, seedOf(id)))
		reviews.requestReview(id, TeacherReviewRequest(places.map { it.place }.toSet()))

		when (stage) {
			Stage.APPROVED, Stage.NEW_CERTIFICATE, Stage.SUSPENDED -> {
				user.status = if (stage == Stage.SUSPENDED) UserStatus.SUSPENDED else UserStatus.ACTIVE
				reviews.list(id).forEach { reviews.markChecked(id, it.id) }
				if (stage == Stage.NEW_CERTIFICATE) reviews.upload(id, TeacherFileKind.CERTIFICATE, picture(TeacherFileKind.CERTIFICATE, seedOf(id) + 1))
			}
			Stage.REJECTED -> {
				user.reviewRequestedAt = null
				user.rejectionReason = "The back of the ID is not clear. Please take the photo again in better light."
			}
			else -> Unit
		}
	}

	private fun user(firstName: String, lastName: String, mailbox: String, relation: Relation?, children: User.() -> Unit) {
		val user = account(firstName, lastName, mailbox, RoleName.USER, UserStatus.ACTIVE)
		user.relation = relation
		user.children()
	}

	private fun User.child(firstName: String, lastName: String, grade: String, schoolType: SchoolType, school: String?) {
		children.create(requireId(), CreateChildRequest(firstName, lastName, grade, schoolType, school))
	}

	private fun account(firstName: String, lastName: String, mailbox: String, role: RoleName, status: UserStatus): User {
		val phone = "+447700900${lastPhone++}"
		return userService.createAccount(firstName, lastName, "$mailbox@example.com", phone, properties.password, setOf(role), status).apply {
			phoneVerified = true
			termsAcceptedAt = Instant.now()
		}
	}

	/** A simple drawing of each kind of document. It has no text, because servers may have no fonts. */
	private fun picture(kind: TeacherFileKind, seed: Int): ByteArray {
		val tint = Color.getHSBColor((seed * 0.17f) % 1f, 0.45f, 0.75f)
		val (width, height) = if (kind == TeacherFileKind.PHOTO) 600 to 600 else 860 to 540
		val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
		image.createGraphics().apply {
			setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
			color = Color(0xF3F5FA)
			fillRect(0, 0, width, height)
			when (kind) {
				TeacherFileKind.PHOTO -> person(0, 0, 600, tint)
				TeacherFileKind.ID_FRONT -> {
					color = tint
					fillRect(0, 0, width, 80)
					person(50, 140, 260, tint)
					lines(360, 160, 440, 6)
				}
				TeacherFileKind.ID_BACK -> {
					lines(60, 70, 740, 5)
					color = Color.DARK_GRAY
					for (bar in 0 until 74) if (bar * 7 % 5 < 3) fillRect(60 + bar * 10, 390, 3 + bar % 4, 100)
				}
				TeacherFileKind.CERTIFICATE -> {
					color = tint
					for (edge in 20..32) drawRect(edge, edge, width - 2 * edge, height - 2 * edge)
					fillRect(width / 2 - 170, 80, 340, 34)
					lines(150, 170, 560, 4)
					color = Color(0xFAA62D)
					fillOval(width / 2 - 50, 380, 100, 100)
				}
			}
			dispose()
		}
		return png(image)
	}

	private fun png(image: BufferedImage) =
		ByteArrayOutputStream().also { check(ImageIO.write(image, "png", it)) { "No PNG writer" } }.toByteArray()

	private fun Graphics2D.person(x: Int, y: Int, size: Int, tint: Color) {
		color = Color(0xDDE3F0)
		fillRect(x, y, size, size)
		color = tint
		fillArc(x + size / 8, y + size * 5 / 8, size * 3 / 4, size * 3 / 4, 0, 180)
		color = Color(0xE8B88F)
		fillOval(x + size * 5 / 16, y + size * 3 / 16, size * 3 / 8, size * 7 / 16)
	}

	private fun Graphics2D.lines(x: Int, y: Int, width: Int, count: Int) {
		color = Color(0xB4BBCB)
		repeat(count) { fillRoundRect(x, y + it * 50, if (it % 2 == 0) width else width * 2 / 3, 18, 18, 18) }
	}

	/** The test accounts do not share their emails. */
	private fun UserRepository.findByEmail(email: String): User? = findAllByEmail(email).firstOrNull()

	private companion object {
		const val FIRST_EMAIL = "teacher1@example.com"
		const val LEARNING_EMAIL = "teacher9@example.com"
		const val INVITED_PHONE = "+447700900140"
		const val BUSY_PHONE = "+447700900144"
	}
}
