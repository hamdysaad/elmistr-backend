package com.elmistr.backend.services

import com.elmistr.backend.entities.OnlinePayment
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.BookingStatus
import com.elmistr.backend.enums.OnlinePaymentStatus
import com.elmistr.backend.enums.PaymentGatewayType
import com.elmistr.backend.enums.PaymentMethod
import com.elmistr.backend.enums.PaymentStatus
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.ServiceUnavailableException
import com.elmistr.backend.repositories.OnlinePaymentRepository
import com.elmistr.backend.repositories.PaymentRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.responses.OnlinePaymentResponse
import com.elmistr.backend.responses.OnlinePaymentRow
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PersonOption
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.services.payments.PaymentNews
import com.elmistr.backend.services.payments.PaymentOrder
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import org.slf4j.LoggerFactory
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate

/** Parents pay a teacher on the page of a payment company. Only a signed message of that company makes a payment paid. */
@Service
class OnlinePaymentService(
	private val online: OnlinePaymentRepository,
	private val payments: PaymentRepository,
	private val users: UserRepository,
	private val groups: TeachingGroupRepository,
	private val paymentService: PaymentService,
	private val payouts: PayoutService,
	private val plans: PlanService,
	private val gateways: PaymentGatewayService,
	transaction: TransactionTemplate,
) : TransactionalService(transaction) {
	private val log = LoggerFactory.getLogger(javaClass)

	fun methods(): List<PaymentMethod> = gateways.methods()

	/** Asking again gives the same page while it can still be used. */
	fun start(userId: UUID, paymentId: UUID, way: PaymentMethod): OnlinePaymentResponse {
		if (way !in gateways.methods()) throw ServiceUnavailableException(ErrorCode.PAYMENT_UNAVAILABLE)
		// Saved first, because the gateway gets its id. Not in the transaction, because the gateway can be slow.
		val (id, order) = inTransaction { prepare(userId, paymentId, way) }
		val made = order?.let { gateways.checkout(it, way) }
		return inTransaction {
			val attempt = online.findByIdOrNull(id).orNotFound(ErrorCode.PAYMENT_NOT_FOUND)
			if (order != null) {
				if (made == null) {
					attempt.status = OnlinePaymentStatus.FAILED
				} else {
					attempt.gateway = made.first
					attempt.orderId = made.second.orderId
					attempt.checkoutUrl = made.second.url
				}
			}
			online.flush()
			attempt.toResponse().takeUnless { order != null && made == null }
		} ?: throw ServiceUnavailableException(ErrorCode.PAYMENT_UNAVAILABLE)
	}

	/** Without an order when there is a page already. */
	private fun prepare(userId: UUID, paymentId: UUID, way: PaymentMethod): Pair<UUID, ((String, String) -> PaymentOrder)?> {
		val teacherId = payments.findTeacherId(paymentId).orNotFound(ErrorCode.PAYMENT_NOT_FOUND)
		users.findLockedById(teacherId)
		val payment = payments.findByIdOrNull(paymentId)?.takeIf { it.user.id == userId }.orNotFound(ErrorCode.PAYMENT_NOT_FOUND)
		if (payment.status != PaymentStatus.DUE) throw ConflictException(ErrorCode.PAYMENT_NOT_DUE)
		val now = now()
		val payBy = payment.booking.payBy.takeIf { payment.booking.status == BookingStatus.ACCEPTED }
		if (payBy != null && payBy <= now) throw ConflictException(ErrorCode.BOOKING_CLOSED)
		val merchantId = payouts.merchantId(teacherId) ?: throw ConflictException(ErrorCode.PAYMENT_WAY_OFF)
		// After the plan of the teacher has ended, groups that were not kept take no new payments. What was used is still paid.
		if (payment.booking.status.isRunning && groups.findByIdOrNull(payment.groupId)?.let(plans::isLocked) == true) throw ConflictException(ErrorCode.PAYMENT_WAY_OFF)
		val payer = payment.user
		val phone = payer.phone ?: throw ConflictException(ErrorCode.PAYMENT_NEEDS_PHONE)

		val open = online.findByPaymentIdOrderByIdDesc(paymentId).find {
			it.way == way && it.status == OnlinePaymentStatus.PENDING && it.checkoutUrl != null && it.expiresAt > now + STILL_USEFUL &&
				it.sessions == payment.sessions && it.missed == payment.missed && it.merchantId == merchantId
		}
		if (open != null) return open.requireId() to null

		val end = now + if (way == PaymentMethod.STORE) STORE_TIME else ONLINE_TIME
		val attempt = online.saveAndFlush(OnlinePayment(payment, way, merchantId, if (payBy == null) end else minOf(payBy, end)))
		val seconds = maxOf(MIN_SECONDS, Duration.between(now, attempt.expiresAt).toSeconds())
		// Without the name of the student, which the payment company does not need.
		val title = "Elmistr, payment ${payment.number}"
		val (firstName, lastName, email) = Triple(payer.firstName, payer.lastName, payer.email)
		val (id, amount) = attempt.requireId() to attempt.amount
		return id to { callbackUrl, returnUrl -> PaymentOrder(id, amount, merchantId, way, title, firstName, lastName, phone, email, seconds, callbackUrl, returnUrl) }
	}

	/** The app asks this after the browser comes back. */
	fun get(userId: UUID, id: UUID): OnlinePaymentResponse = inTransaction {
		online.findByIdOrNull(id)?.takeIf { it.user.id == userId }.orNotFound(ErrorCode.PAYMENT_NOT_FOUND).toResponse()
	}

	/** The latest first. A teacher only sees what was paid. */
	fun list(filter: MoneyFilter, status: OnlinePaymentStatus?, needsReview: Boolean?, page: Int, size: Int): PageResponse<OnlinePaymentRow> = inTransaction {
		val now = Instant.now()
		val wanted = Specification<OnlinePayment> { row, _, sql ->
			val saved = row.get<OnlinePaymentStatus>("status")
			val expires = row.get<Instant>("expiresAt")
			fun name(person: String) = row.get<User>(person).let { sql.concat(sql.concat(it.get("firstName"), " "), it.get<String>("lastName")) }
			sql.and(*listOfNotNull(
				filter.teacherId?.let { sql.equal(row.get<User>("teacher").get<UUID>("id"), it) },
				filter.userId?.let { sql.equal(row.get<User>("user").get<UUID>("id"), it) },
				filter.search?.trim()?.lowercase()?.ifEmpty { null }?.let { text ->
					sql.or(*listOf(row.get<String>("studentName"), name("user"), name("teacher")).map { sql.greaterThan(sql.locate(sql.lower(it), text), 0) }.toTypedArray())
				},
				when (status) {
					null -> null
					OnlinePaymentStatus.PENDING -> sql.and(sql.equal(saved, status), sql.greaterThan(expires, now))
					OnlinePaymentStatus.EXPIRED -> sql.and(sql.equal(saved, OnlinePaymentStatus.PENDING), sql.lessThanOrEqualTo(expires, now))
					else -> sql.equal(saved, status)
				},
				needsReview?.let { sql.equal(row.get<Boolean>("needsReview"), it) },
			).toTypedArray())
		}
		online.findAll(wanted, pageOf(page, size, null, emptyMap(), Sort.by(Sort.Direction.DESC, "createdAt"))).map {
			OnlinePaymentRow(it.toResponse(), it.teacher.toOption(), it.user.toOption(), PersonOption(it.childId ?: it.user.requireId(), it.studentName), it.gateway)
		}.toResponse()
	}

	/** An admin gave the money back at the payment company. */
	fun markReviewed(id: UUID) = inTransaction { online.findByIdOrNull(id).orNotFound(ErrorCode.PAYMENT_NOT_FOUND).needsReview = false }

	/** Gateways can send the same news more than once, and in any order. */
	fun receive(type: PaymentGatewayType, body: String, signature: String?) {
		val news = gateways.read(type, body, signature)
		if (news !is PaymentNews.Result) return
		val (id, teacherId) = inTransaction { online.findByGatewayAndOrderId(type, news.orderId)?.let { it.requireId() to it.teacher.requireId() } } ?: run {
			log.warn("{} sent news about the unknown order {}", type, news.orderId)
			return
		}
		inTransaction {
			// First of all, so that two messages wait for each other.
			users.findLockedById(teacherId)
			record(online.findByIdOrNull(id).orNotFound(ErrorCode.PAYMENT_NOT_FOUND), news)
		}
	}

	private fun record(attempt: OnlinePayment, news: PaymentNews.Result) {
		// A card can be refused first and accepted later, but not the other way round.
		if (attempt.status == OnlinePaymentStatus.PAID) return
		attempt.transactionId = news.transactionId
		attempt.cardEnding = news.cardEnding
		if (!news.paid) {
			// The page still works, so the parent can try another card.
			return
		}
		attempt.status = OnlinePaymentStatus.PAID
		attempt.paidAt = now()
		val isRight = news.cents == attempt.amount * 100L && news.currency == "EGP"
		attempt.needsReview = !isRight || !paymentService.paidOnline(attempt)
		if (attempt.needsReview) log.warn("The money of the online payment {} arrived, but was not needed", attempt.id)
	}

	private fun OnlinePayment.toResponse(): OnlinePaymentResponse {
		val status = statusAt(Instant.now())
		return OnlinePaymentResponse(
			requireId(), payment.requireId(), payment.booking.requireId(), way, amount, status, checkoutUrl.takeIf { status == OnlinePaymentStatus.PENDING }, expiresAt,
			paidAt, cardEnding, transactionId.takeIf { status == OnlinePaymentStatus.PAID }, needsReview,
		)
	}

	private fun User.toOption() = PersonOption(requireId(), fullName)

	/** As precise as the database. */
	private fun now(): Instant = Instant.now().truncatedTo(ChronoUnit.MICROS)

	private companion object {
		val ONLINE_TIME: Duration = Duration.ofHours(1)
		/** A code that is paid in a store. */
		val STORE_TIME: Duration = Duration.ofDays(2)
		/** A page with less time left is not given again. */
		val STILL_USEFUL: Duration = Duration.ofMinutes(5)
		const val MIN_SECONDS = 60L
	}
}
