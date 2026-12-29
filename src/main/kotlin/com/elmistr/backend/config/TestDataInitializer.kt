package com.elmistr.backend.config

import com.elmistr.backend.entities.Center
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.Relation
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.SchoolType
import com.elmistr.backend.enums.TeacherFileKind
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.repositories.CenterRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.CreateChildRequest
import com.elmistr.backend.requests.PlaceRequest
import com.elmistr.backend.requests.PlacesAndPricesRequest
import com.elmistr.backend.requests.PriceRequest
import com.elmistr.backend.requests.TeacherReviewRequest
import com.elmistr.backend.requests.UpdateTeacherProfileRequest
import com.elmistr.backend.services.ChildService
import com.elmistr.backend.services.PlacesAndPricesService
import com.elmistr.backend.services.TeacherProfileService
import com.elmistr.backend.services.TeacherReviewService
import com.elmistr.backend.services.UserService
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate
import java.awt.Color
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.time.Instant
import javax.imageio.ImageIO
import com.elmistr.backend.enums.CenterMediaKind
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.repositories.CenterMediaRepository
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.services.CenterService
import com.elmistr.backend.services.CenterMediaService
import com.elmistr.backend.services.MembershipService
import org.springframework.core.io.ByteArrayResource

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
	private val transaction: TransactionTemplate,
) : ApplicationRunner {
	private val log = LoggerFactory.getLogger(javaClass)
	private var lastPhone = 100

	override fun run(args: ApplicationArguments) {
		val first = users.findByEmail(FIRST_EMAIL) == null
		val learning = users.findByEmail(LEARNING_EMAIL) == null
		val desk = users.findByEmail("center1@example.com") == null
		val secondDesk = users.findByEmail("center2@example.com") == null
		if (!first && !learning && !desk && !secondDesk) return
		// All or nothing, so a failure can simply be tried again.
		transaction.executeWithoutResult {
			if (first) {
				teachers()
				users()
			}
			if (learning) learning()
			if (desk) centerAccount("Salma", "Fouad", "center1", "Nile Learning Center", phone = 130)
			if (secondDesk) centerAccount("Karim", "Nabil", "center2", "سنتر النور", phone = 131)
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

	/** Someone who signs in for a center. */
	private fun centerAccount(firstName: String, lastName: String, mailbox: String, centerName: String, phone: Int) {
		val center = centers.findAll().find { it.name == centerName } ?: return
		lastPhone = phone
		account(firstName, lastName, mailbox, RoleName.CENTER, UserStatus.ACTIVE).managedCenterId = center.requireId()
	}

	/** [number] is the one in their email address. */
	private fun activeTeacher(number: Int): Long? =
		users.findByEmail("teacher$number@example.com")?.takeIf { it.status == UserStatus.ACTIVE && RoleName.TEACHER in it.roleNames() }?.requireId()

	private fun childJoins(mailbox: String, firstName: String, teachers: List<Int>, centers: List<Long>) {
		val user = users.findByEmail("$mailbox@example.com") ?: return
		val child = childRepository.findByUserIdOrderById(user.requireId()).find { it.firstName == firstName } ?: return
		user.join(StudentKind.CHILD, child.requireId(), teachers, centers)
	}

	private fun User.join(kind: StudentKind, id: Long, teachers: List<Int>, centers: List<Long>) {
		for (teacher in teachers.mapNotNull(::activeTeacher)) memberships.addTeacher(requireId(), kind, id, teacher)
		for (center in centers) memberships.addCenter(requireId(), kind, id, center)
	}

	private fun center(name: String, address: String, lat: Double, lng: Double): Long {
		val center = centers.findAll().find { it.name == name } ?: Center(name, address)
		if (center.lat == null) {
			center.lat = lat
			center.lng = lng
		}
		center.active = true
		val id = centers.saveAndFlush(center).requireId()
		if (centerPictures.countByCenterIdAndKind(id, CenterMediaKind.IMAGE) == 0L) {
			for (view in 0..1) building(id * 2 + view).let { centerMedia.upload(id, ByteArrayResource(it), it.size.toLong()) }
		}
		return id
	}

	private fun building(seed: Long): ByteArray {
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
		for (kind in TeacherFileKind.entries) reviews.upload(id, kind, picture(kind, user.requireId()))
		reviews.requestReview(id, TeacherReviewRequest(places.map { it.place }.toSet()))

		when (stage) {
			Stage.APPROVED, Stage.NEW_CERTIFICATE, Stage.SUSPENDED -> {
				user.status = if (stage == Stage.SUSPENDED) UserStatus.SUSPENDED else UserStatus.ACTIVE
				reviews.list(id).forEach { reviews.markChecked(id, it.id) }
				if (stage == Stage.NEW_CERTIFICATE) reviews.upload(id, TeacherFileKind.CERTIFICATE, picture(TeacherFileKind.CERTIFICATE, id + 1))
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
	private fun picture(kind: TeacherFileKind, seed: Long): ByteArray {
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

	private companion object {
		const val FIRST_EMAIL = "teacher1@example.com"
		const val LEARNING_EMAIL = "teacher9@example.com"
	}
}
