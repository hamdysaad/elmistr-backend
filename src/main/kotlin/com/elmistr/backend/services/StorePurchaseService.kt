package com.elmistr.backend.services

import com.elmistr.backend.entities.PlanPayment
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.StoreAccount
import com.elmistr.backend.entities.StorePurchase
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.PlanPeriod
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.StorePurchaseStatus
import com.elmistr.backend.enums.StoreType
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.InvalidFieldsException
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.exceptions.ServiceUnavailableException
import com.elmistr.backend.repositories.PlanPaymentRepository
import com.elmistr.backend.repositories.StorePurchaseRepository
import com.elmistr.backend.repositories.TeacherPlanRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.ConfirmPurchaseRequest
import com.elmistr.backend.responses.BuyingResponse
import com.elmistr.backend.responses.ConfirmedPurchaseResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PersonOption
import com.elmistr.backend.responses.PlanPaymentResponse
import com.elmistr.backend.responses.StorePurchaseResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.services.stores.StoreProduct
import com.elmistr.backend.services.stores.StoreState
import java.math.RoundingMode
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import org.slf4j.LoggerFactory
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate

/** Teachers buy plans in the stores. Whatever the app or a notification says, only the answer of the store itself gives a plan. */
@Service
class StorePurchaseService(
	private val stores: StoreAccountService,
	private val purchases: StorePurchaseRepository,
	private val payments: PlanPaymentRepository,
	private val teacherPlans: TeacherPlanRepository,
	private val users: UserRepository,
	private val plans: PlanService,
	transaction: TransactionTemplate,
) : TransactionalService(transaction) {
	private val log = LoggerFactory.getLogger(javaClass)

	fun buying(teacherId: UUID) = BuyingResponse(stores.active(), teacherId)

	/** The app calls it after buying, and to look again. */
	fun confirm(teacherId: UUID, request: ConfirmPurchaseRequest): ConfirmedPurchaseResponse {
		val product = StoreProduct.of(request.productId) ?: throw InvalidFieldsException(mapOf("productId" to "validation.invalid"))
		val account = stores.ready(request.store)?.takeIf { it.active } ?: throw ServiceUnavailableException(ErrorCode.STORE_UNAVAILABLE)
		val state = stores.ask(account) { find(it, request.token, product.period) } ?: throw NotFoundException(ErrorCode.STORE_PURCHASE_NOT_FOUND)
		if (StoreProduct.of(state.productId) == null) throw NotFoundException(ErrorCode.STORE_PURCHASE_NOT_FOUND)
		if (state.isTest && !account.allowsTests) throw ConflictException(ErrorCode.STORE_TEST_PURCHASE)
		val id = save(account, state, teacherId) ?: throw ConflictException(ErrorCode.STORE_PURCHASE_TAKEN)
		return inTransaction {
			val purchase = purchases.findByIdOrNull(id).orNotFound(ErrorCode.STORE_PURCHASE_NOT_FOUND)
			ConfirmedPurchaseResponse(purchase.status, purchase.teacherPlanId != null, purchase.needsReview, plans.of(teacherId))
		}
	}

	/** Stores send the same news more than once, and in any order. That does not matter, because we ask for the state of now. */
	fun receive(type: StoreType, key: String, body: String) {
		if (!stores.isKey(type, key)) throw BadRequestException(ErrorCode.INVALID_STORE_NOTIFICATION)
		val account = stores.ready(type) ?: throw ServiceUnavailableException(ErrorCode.STORE_UNAVAILABLE)
		val news = stores.read(type, body) ?: return
		stores.ask(account) { find(it, news.key, news.period) }?.let { update(account, it) }
		val refunded = news.refundedOrder ?: return
		if (stores.ask(account) { isRefunded(it, refunded) }) {
			inTransaction { payments.findByStoreAndOrderId(type, refunded)?.let { it.refundedAt = it.refundedAt ?: now() } }
		}
	}

	/** Those about which a notification may have been lost. */
	fun findToCheck(): List<UUID> {
		val now = Instant.now()
		return purchases.findToCheck(now.minus(CHECK_AGAIN), now.minus(TOO_OLD), now, PageRequest.of(0, MOST_AT_ONCE))
	}

	fun check(id: UUID) {
		val purchase = purchases.findByIdOrNull(id) ?: return
		val account = stores.ready(purchase.store) ?: return
		val state = stores.ask(account) { find(it, purchase.purchaseKey, purchase.period) }
		if (state != null) return update(account, state)
		inTransaction {
			users.findLockedById(purchase.teacherId)
			val gone = purchases.findByIdOrNull(id) ?: return@inTransaction
			gone.checkedAt = now()
			if (gone.status == StorePurchaseStatus.WAITING) gone.status = StorePurchaseStatus.FAILED
			if (gone.period == PlanPeriod.MONTH && gone.status == StorePurchaseStatus.PAID) gone.status = StorePurchaseStatus.ENDED
			gone.renews = false
		}
	}

	private fun update(account: StoreAccount, state: StoreState) {
		if (StoreProduct.of(state.productId) == null || (state.isTest && !account.allowsTests)) return
		if (save(account, state, null) == null) log.warn("{} told about a purchase of {} that is of no teacher here", account.type, state.productId)
	}

	/** Null when it is of another teacher than the [claimer], or of nobody that we know. */
	private fun save(account: StoreAccount, state: StoreState, claimer: UUID?): UUID? {
		val teacherId = inTransaction { ownerOf(account.type, state, claimer) }?.takeIf { claimer == null || it == claimer } ?: return null
		val (id, isStarted) = inTransaction {
			// First of all, so that the app and a notification wait for each other.
			users.findLockedById(teacherId)
			val purchase = record(account.type, state, teacherId)
			purchase.requireId() to (purchase.status == StorePurchaseStatus.PAID && purchase.teacherPlanId != null)
		}
		if (state.isUnfinished && isStarted) finish(account, state, id)
		return id
	}

	/** The plan runs already, so a problem here is only logged. It is tried again later. */
	private fun finish(account: StoreAccount, state: StoreState, id: UUID) {
		try {
			stores.ask(account) { finish(it, state) }
			inTransaction { purchases.findByIdOrNull(id)?.finished = true }
		} catch (ex: ServiceUnavailableException) {
			log.warn("The purchase {} is not finished at {} yet", id, account.type)
		}
	}

	private fun ownerOf(store: StoreType, state: StoreState, claimer: UUID?): UUID? {
		val saved = purchases.findByStoreAndPurchaseKey(store, state.key)
		val told = state.accountId?.takeIf { id -> users.findByIdOrNull(id)?.roles?.any { it.name == RoleName.TEACHER } == true }
		return when {
			saved == null -> told ?: claimer
			// The same store account can later pay for another teacher.
			told != null && saved.status != StorePurchaseStatus.PAID -> told
			else -> saved.teacherId
		}
	}

	private fun record(store: StoreType, state: StoreState, teacherId: UUID): StorePurchase {
		val product = checkNotNull(StoreProduct.of(state.productId))
		val saved = purchases.findByStoreAndPurchaseKey(store, state.key)
		val purchase = saved ?: purchases.save(StorePurchase(teacherId, store, state.key, product.id, product.plan, product.period, state.status, now()))
		val wasRefunded = purchase.status == StorePurchaseStatus.REFUNDED && saved != null
		if (purchase.teacherId != teacherId) {
			purchase.teacherId = teacherId
			purchase.teacherPlanId = null
		}
		purchase.productId = product.id
		purchase.plan = product.plan
		purchase.period = product.period
		purchase.status = state.status
		purchase.renews = state.renews
		purchase.expiresAt = state.expiresAt
		purchase.isTest = state.isTest
		purchase.checkedAt = now()
		if (!state.isUnfinished) purchase.finished = true
		purchases.flush()
		val isNewPayment = recordPayment(purchase, state)

		val started = purchase.teacherPlanId?.let(teacherPlans::findByIdOrNull)
		val lastDay = state.expiresAt?.let(Season::dayOf)
		when (state.status) {
			StorePurchaseStatus.PAID -> {
				if (started != null && started.stoppedAt == null && started.plan == product.plan && plans.isLatest(started)) {
					if (lastDay != null) plans.movePaid(started, lastDay)
				} else if (started == null || started.stoppedAt == null || isNewPayment) {
					start(purchase, product, lastDay, state, isNewPayment)
				}
			}
			StorePurchaseStatus.ENDED -> if (started != null && started.stoppedAt == null && lastDay != null && lastDay < started.endDate) plans.movePaid(started, lastDay)
			StorePurchaseStatus.REFUNDED -> if (started != null && !wasRefunded) {
				// Another plan was paid with only the difference to this one, or this one with the difference to another.
				if (started.stoppedAt != null || product.from != null) purchase.needsReview = true
				plans.stopPaid(started)
			}
			StorePurchaseStatus.WAITING, StorePurchaseStatus.FAILED -> Unit
		}
		purchases.flush()
		return purchase
	}

	private fun start(purchase: StorePurchase, product: StoreProduct, lastDay: LocalDate?, state: StoreState, isNewPayment: Boolean) {
		val before = state.replaces?.let { purchases.findByStoreAndPurchaseKey(purchase.store, it) }?.teacherPlanId
		val plan = plans.startPaid(purchase.teacherId, product, lastDay, setOfNotNull(purchase.teacherPlanId, before))
		if (plan != null) {
			purchase.teacherPlanId = plan.requireId()
			purchase.needsReview = false
		} else if (isNewPayment) {
			purchase.needsReview = true
			log.warn("The purchase {} is paid, but its plan could not be started", purchase.id)
		}
	}

	/** Whether the store took money since the last time. */
	private fun recordPayment(purchase: StorePurchase, state: StoreState): Boolean {
		val order = state.order?.takeIf { state.status != StorePurchaseStatus.WAITING && state.status != StorePurchaseStatus.FAILED } ?: return false
		val saved = payments.findByStoreAndOrderId(purchase.store, order.id)
		val payment = saved ?: payments.save(
			PlanPayment(
				purchase.requireId(), purchase.teacherId, purchase.store, order.id, purchase.plan, purchase.period, order.amount?.setScale(2, RoundingMode.HALF_UP), order.currency,
				order.paidAt.truncatedTo(ChronoUnit.MICROS),
			),
		)
		if (order.isRefunded) payment.refundedAt = payment.refundedAt ?: now()
		payments.flush()
		return saved == null
	}

	/** The receipts of a teacher, the latest first. */
	fun receipts(teacherId: UUID, page: Int, size: Int): PageResponse<PlanPaymentResponse> =
		payments.findByTeacherId(teacherId, pageOf(page, size, null, emptyMap(), Sort.by(Sort.Direction.DESC, "paidAt"))).map { it.toResponse() }.toResponse()

	/** For admins, the latest first. */
	fun list(search: String?, teacherId: UUID?, store: StoreType?, status: StorePurchaseStatus?, needsReview: Boolean?, page: Int, size: Int): PageResponse<StorePurchaseResponse> = inTransaction {
		val wanted = Specification<StorePurchase> { row, query, sql ->
			val text = search?.trim()?.lowercase()?.ifEmpty { null }
			val named = text?.let {
				val found = query!!.subquery(UUID::class.java)
				val user = found.from(User::class.java)
				val name = sql.concat(sql.concat(user.get("firstName"), " "), user.get<String>("lastName"))
				found.select(user.get("id")).where(sql.equal(user.get<UUID>("id"), row.get<UUID>("teacherId")), sql.greaterThan(sql.locate(sql.lower(name), it), 0))
				sql.exists(found)
			}
			sql.and(*listOfNotNull(
				named,
				teacherId?.let { sql.equal(row.get<UUID>("teacherId"), it) },
				store?.let { sql.equal(row.get<StoreType>("store"), it) },
				status?.let { sql.equal(row.get<StorePurchaseStatus>("status"), it) },
				needsReview?.let { sql.equal(row.get<Boolean>("needsReview"), it) },
			).toTypedArray())
		}
		val found = purchases.findAll(wanted, pageOf(page, size, null, emptyMap(), Sort.by(Sort.Direction.DESC, "createdAt")))
		val names = users.findAllById(found.content.map { it.teacherId }.toSet()).associate { it.requireId() to it.fullName }
		val paid = payments.findByPurchaseIdInOrderByPaidAtDesc(found.content.map { it.requireId() }).groupBy { it.purchaseId }
		found.map {
			StorePurchaseResponse(
				it.requireId(), PersonOption(it.teacherId, names[it.teacherId].orEmpty()), it.store, it.plan, it.period, it.status, it.renews, it.expiresAt, it.isTest, it.needsReview,
				paid[it.id].orEmpty().map { payment -> payment.toResponse() },
			)
		}.toResponse()
	}

	/** An admin has sorted it out with the teacher or the store. */
	fun markReviewed(id: UUID) = inTransaction { purchases.findByIdOrNull(id).orNotFound(ErrorCode.STORE_PURCHASE_NOT_FOUND).needsReview = false }

	private fun PlanPayment.toResponse() = PlanPaymentResponse(requireId(), store, plan, period, amount, currency, paidAt, orderId, refundedAt)

	/** As precise as the database. */
	private fun now(): Instant = Instant.now().truncatedTo(ChronoUnit.MICROS)

	private companion object {
		val CHECK_AGAIN: Duration = Duration.ofHours(1)
		/** Stores forget purchases after some time. */
		val TOO_OLD: Duration = Duration.ofDays(400)
		const val MOST_AT_ONCE = 20
	}
}
