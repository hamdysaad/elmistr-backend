package com.elmistr.backend.services

import com.elmistr.backend.entities.Plan
import com.elmistr.backend.entities.PlanPayment
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.TeacherPlan
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.enums.GroupPlanStatus
import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.enums.PlanPeriod
import com.elmistr.backend.enums.SeasonStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.InvalidFieldsException
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.PlanPaymentRepository
import com.elmistr.backend.repositories.PlanRepository
import com.elmistr.backend.repositories.PlanSettingsRepository
import com.elmistr.backend.repositories.SeasonRepository
import com.elmistr.backend.repositories.StorePurchaseRepository
import com.elmistr.backend.repositories.TeacherPlanRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.GivePlanRequest
import com.elmistr.backend.requests.UpdatePlanRequest
import com.elmistr.backend.responses.AuditPerson
import com.elmistr.backend.responses.CashPaymentResponse
import com.elmistr.backend.responses.EndedPlanResponse
import com.elmistr.backend.responses.PlanChoiceResponse
import com.elmistr.backend.responses.PlanGroupResponse
import com.elmistr.backend.responses.PlanHistoryResponse
import com.elmistr.backend.responses.PlanRenewalResponse
import com.elmistr.backend.responses.PlanSettingsResponse
import com.elmistr.backend.responses.TeacherPlanDetailsResponse
import com.elmistr.backend.responses.TeacherPlanResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.services.stores.StoreProduct
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * How many students a teacher can have, and what happens when there are more. Only a teacher's own groups count: those of
 * centers are never limited. Nothing is refused while the limits are off.
 */
@Service
@Transactional
class PlanService(
	private val plans: PlanRepository,
	private val settings: PlanSettingsRepository,
	private val teacherPlans: TeacherPlanRepository,
	private val groups: TeachingGroupRepository,
	private val seasons: SeasonRepository,
	private val users: UserRepository,
	private val purchases: StorePurchaseRepository,
	private val payments: PlanPaymentRepository,
) : BaseService() {

	@Transactional(readOnly = true)
	fun settings() = PlanSettingsResponse(limitsOn(), all().map { it.toResponse() })

	fun setLimitsOn(on: Boolean): PlanSettingsResponse {
		settings.findAll().single().limitsOn = on
		return settings()
	}

	/** Teachers who already have a plan keep what they paid, but get the new limit. */
	fun update(code: PlanCode, request: UpdatePlanRequest): PlanSettingsResponse {
		val isBiggest = code == PlanCode.entries.last()
		if ((request.maxStudents == null) != isBiggest) throw InvalidFieldsException(mapOf("maxStudents" to "validation.invalid"))
		if (code == PlanCode.FREE && request.monthlyPrice + request.seasonPrice > 0) throw InvalidFieldsException(mapOf("monthlyPrice" to "validation.invalid"))
		val all = all()
		val plan = all.single { it.code == code }
		plan.maxStudents = request.maxStudents
		plan.monthlyPrice = request.monthlyPrice
		plan.seasonPrice = request.seasonPrice
		if (all.mapNotNull { it.maxStudents }.zipWithNext().any { (smaller, bigger) -> smaller >= bigger }) throw BadRequestException(ErrorCode.INVALID_PLAN_LIMIT)
		return settings()
	}

	@Transactional(readOnly = true)
	fun of(teacherId: UUID): TeacherPlanResponse {
		val on = limitsOn()
		val current = current(teacherId)
		val plan = planOf(current)
		val own = groups.findOwnOpen(teacherId, Season.today())
		val purchase = current?.let { purchases.findByTeacherPlanIdIn(listOf(it.requireId())).firstOrNull() }
		val usage = Usage(plan.maxStudents, own, renewUntil(teacherId))
		// While the limits are off nothing is locked, so all students count.
		val used = if (on) usage.used else usage.total
		return TeacherPlanResponse(
			on, plan.toResponse(), current?.period, current?.startDate, current?.endDate, current?.price, purchase?.store, purchase?.renews == true, used,
			plan.maxStudents?.let { maxOf(0, it - used) }, canOpenOldSeasons(teacherId), on && usage.mustChoose, on && usage.canChoose,
			usage.renewUntil?.let { until -> teacherPlans.findFirstByTeacherIdOrderByIdDesc(teacherId)?.let { EndedPlanResponse(it.plan, it.period, it.lastDay, until) } },
			own.map { PlanGroupResponse(it.requireId(), it.name, it.students.size, if (on) usage.statusOf(it) else GroupPlanStatus.OPEN, it.kept, it.paidUntil) },
		)
	}

	/** What the teacher can move to, without the free plan. */
	@Transactional(readOnly = true)
	fun choices(teacherId: UUID): List<PlanChoiceResponse> {
		val current = current(teacherId)
		val months = seasonFor(teacherId, null)?.let { ChronoUnit.MONTHS.between(it.startDate, it.endDate.plusDays(1)) }
		val renewing = purchases.hasRenewing(teacherId)
		return all().filter { it.code != PlanCode.FREE }.map { plan ->
			PlanChoiceResponse(
				plan.code, plan.maxStudents, plan.monthlyPrice, plan.seasonPrice, months?.let { maxOf(0, (it * plan.monthlyPrice).toInt() - plan.seasonPrice) },
				due(plan, PlanPeriod.MONTH, current), due(plan, PlanPeriod.SEASON, current), plan.code > (current?.plan ?: PlanCode.FREE),
				StoreProduct(plan.code, PlanPeriod.MONTH).takeIf { current == null || (current.period == PlanPeriod.MONTH && plan.code > current.plan) }?.id,
				seasonProduct(teacherId, plan.code, current).takeUnless { renewing }?.id,
			)
		}
	}

	/**
	 * The rest is read only until there is a bigger plan, after its paid sessions. While the teacher can still renew, the choice
	 * only counts later and can be changed. After that it cannot, or a teacher could go around the limit.
	 */
	fun keep(teacherId: UUID, groupIds: Set<UUID>): TeacherPlanResponse {
		lock(teacherId)
		val usage = usage(teacherId)
		if (!limitsOn() || !usage.canChoose) throw ConflictException(ErrorCode.PLAN_NOTHING_TO_CHOOSE)
		if (usage.groups.count { it.id in groupIds } != groupIds.size) throw NotFoundException(ErrorCode.GROUP_NOT_FOUND)
		usage.groups.forEach { it.kept = it.id in groupIds }
		if (usage.hasKeptTooMany) throw ConflictException(ErrorCode.PLAN_TOO_MANY_KEPT, usage.kept, checkNotNull(usage.limit))
		groups.flush()
		return of(teacherId)
	}

	@Transactional(readOnly = true)
	fun details(teacherId: UUID): TeacherPlanDetailsResponse {
		val history = teacherPlans.findByTeacherIdOrderByIdDesc(teacherId)
		val names = users.findAllById(history.mapNotNull { it.createdBy }.toSet()).associate { it.id to it.fullName }
		val stores = purchases.findByTeacherPlanIdIn(history.map { it.requireId() }).associate { it.teacherPlanId to it.store }
		val cash = payments.findByTeacherPlanIdIn(history.map { it.requireId() }).associate { it.teacherPlanId to CashPaymentResponse(checkNotNull(it.amount), it.paidAt) }
		return TeacherPlanDetailsResponse(
			of(teacherId),
			history.map {
				val by = it.createdBy?.takeIf { id -> id != teacherId }?.let { id -> AuditPerson(id, names[id].orEmpty()) }
				PlanHistoryResponse(it.requireId(), it.plan, it.period, it.price, it.startDate, it.endDate, it.stoppedAt, by, stores[it.id], cash[it.id])
			},
			history.firstOrNull()?.takeIf { current(teacherId) == null }?.let {
				PlanRenewalResponse(it.plan, it.period, it.lastDay, plan(it.plan).price(it.period), endOf(teacherId, it.plan, it.period, null))
			},
		)
	}

	/** Starts today and replaces the current plan. The same plan again makes it longer, and another for the same period ends on the same day. */
	fun give(teacherId: UUID, request: GivePlanRequest): TeacherPlanDetailsResponse {
		if (request.plan == PlanCode.FREE) throw InvalidFieldsException(mapOf("plan" to "validation.invalid"))
		lock(teacherId)
		val current = current(teacherId)
		val end = endOf(teacherId, request.plan, request.period, current) ?: throw ConflictException(ErrorCode.PLAN_NEEDS_SEASON)
		begin(teacherId, request.plan, request.period, current, end)
		return details(teacherId)
	}

	/** The last plan again, after it ended. The admin who asks for it has received the whole price in cash. */
	fun renew(teacherId: UUID): TeacherPlanDetailsResponse {
		// So that two clicks do not count the money twice.
		lock(teacherId)
		if (current(teacherId) != null) throw ConflictException(ErrorCode.PLAN_NOT_ENDED)
		val last = teacherPlans.findFirstByTeacherIdOrderByIdDesc(teacherId) ?: throw ConflictException(ErrorCode.PLAN_NOTHING_TO_RENEW)
		val end = endOf(teacherId, last.plan, last.period, null) ?: throw ConflictException(ErrorCode.PLAN_NEEDS_SEASON)
		val renewed = begin(teacherId, last.plan, last.period, null, end)
		payments.saveAndFlush(PlanPayment(null, teacherId, null, null, renewed.plan, renewed.period, renewed.price.toBigDecimal().setScale(2), "EGP", now(), renewed.requireId()))
		return details(teacherId)
	}

	/** The one of now, or that ended last. Null when the teacher was always on the free plan. */
	fun latest(teacherId: UUID): TeacherPlan? = teacherPlans.findFirstByTeacherIdOrderByIdDesc(teacherId)

	/** Whether no other plan came after it. */
	fun isLatest(plan: TeacherPlan): Boolean = latest(plan.teacherId)?.id == plan.id

	/** What the teacher can buy now to have this plan for a season. */
	private fun seasonProduct(teacherId: UUID, code: PlanCode, current: TeacherPlan?): StoreProduct? {
		if (current != null && code < current.plan) return null
		if (current?.period == PlanPeriod.SEASON && code > current.plan) return StoreProduct(code, PlanPeriod.SEASON, current.plan)
		return StoreProduct(code, PlanPeriod.SEASON).takeIf { endOf(teacherId, code, PlanPeriod.SEASON, current) != null }
	}

	/**
	 * Starts what was paid in a store. Null when it does not fit the plan that the teacher has now, or without a season for it.
	 * It can always replace one of [replaceable], which are from the same subscription. The teacher must be locked.
	 */
	fun startPaid(teacherId: UUID, product: StoreProduct, lastDay: LocalDate?, replaceable: Set<UUID>): TeacherPlan? {
		val current = current(teacherId)
		val fits = when {
			product.from != null -> current?.period == PlanPeriod.SEASON && current.plan == product.from
			current == null || current.id in replaceable -> true
			// A store took a month that the teacher has already paid in cash.
			product.period == PlanPeriod.MONTH && product.plan == current.plan && payments.findByTeacherPlanIdIn(listOf(current.requireId())).isNotEmpty() -> false
			product.period == PlanPeriod.MONTH -> current.period == PlanPeriod.MONTH && product.plan >= current.plan
			else -> product.plan >= current.plan
		}
		val end = if (product.period == PlanPeriod.MONTH) lastDay else endOf(teacherId, product.plan, PlanPeriod.SEASON, current)
		if (!fits || end == null || end < Season.today()) return null
		return begin(teacherId, product.plan, product.period, current, end)
	}

	/** A month was renewed, or ended. The teacher must be locked. */
	fun movePaid(paid: TeacherPlan, lastDay: LocalDate) {
		// So the teacher is asked again when it ends another time.
		if (paid.endDate < Season.today() && lastDay >= Season.today()) groups.findOwnOpen(paid.teacherId, Season.today()).forEach { it.kept = true }
		paid.endDate = maxOf(lastDay, paid.startDate)
		teacherPlans.flush()
	}

	/** The store gave the money back. */
	fun stopPaid(paid: TeacherPlan) {
		paid.stoppedAt = paid.stoppedAt ?: now()
		teacherPlans.flush()
	}

	/** Only the difference when moving to a bigger plan for the same period. */
	private fun due(plan: Plan, period: PlanPeriod, current: TeacherPlan?): Int =
		maxOf(0, plan.price(period) - (current?.takeIf { plan.code > it.plan && it.period == period }?.price ?: 0))

	/** The last day of a plan that starts today. Null without a season for it. */
	private fun endOf(teacherId: UUID, code: PlanCode, period: PlanPeriod, current: TeacherPlan?): LocalDate? {
		val renewed = current?.takeIf { it.plan == code }
		return when {
			current != null && renewed == null && current.period == period -> current.endDate
			// The end is the last day, so a month from 12 October ends on 11 November.
			period == PlanPeriod.MONTH -> (renewed?.endDate?.plusDays(1) ?: Season.today()).plusMonths(1).minusDays(1)
			else -> seasonFor(teacherId, renewed?.endDate)?.endDate
		}
	}

	private fun begin(teacherId: UUID, code: PlanCode, period: PlanPeriod, current: TeacherPlan?, end: LocalDate): TeacherPlan {
		current?.stoppedAt = now()
		val started = teacherPlans.saveAndFlush(TeacherPlan(teacherId, code, period, plan(code).price(period), Season.today(), end))
		// So the teacher is asked again when this one ends.
		groups.findOwnOpen(teacherId, Season.today()).forEach { it.kept = true }
		groups.flush()
		return started
	}

	/** The teacher is on the free plan from now on, and has some days to renew. */
	fun stop(teacherId: UUID): TeacherPlanDetailsResponse {
		lock(teacherId)
		current(teacherId).orNotFound(ErrorCode.PLAN_NOT_FOUND).stoppedAt = now()
		teacherPlans.flush()
		return details(teacherId)
	}

	/** Refuses [change] when it adds students to a group and there are then more than the plan allows. The teacher must be locked. */
	fun <T> adding(group: TeachingGroup, change: () -> T): T {
		val teacherId = group.season.teacherId?.takeIf { limitsOn() } ?: return change()
		// Counted now, because the groups are the same objects after the change.
		val before = usage(teacherId)
		val wasRestricted = before.isRestricted
		val (totalBefore, keptBefore) = before.total to before.kept
		val result = change()
		val limit = before.limit ?: return result
		val after = usage(teacherId)
		// With locked groups only the students in the others count. Those who were there before the plan ended may stay.
		val tooMany = if (wasRestricted) after.kept > maxOf(limit, keptBefore) else after.total > maxOf(limit, totalBefore)
		if (tooMany) {
			val plan = planOf(current(teacherId))
			val next = all().first { it.code > plan.code }
			throw ConflictException(ErrorCode.PLAN_FULL, plan.code.title, limit, next.code.title, next.monthlyPrice, next.seasonPrice)
		}
		return result
	}

	/** Before changing a group. */
	fun requireUnlocked(group: TeachingGroup) {
		val teacherId = group.season.teacherId?.takeIf { limitsOn() } ?: return
		val usage = usage(teacherId)
		if (usage.statusOf(group) == GroupPlanStatus.OPEN) return
		throw ConflictException(if (usage.mustChoose) ErrorCode.PLAN_CHOOSE_GROUPS else ErrorCode.PLAN_GROUP_LOCKED)
	}

	/** The teacher's plan ended, and they did not keep this group. */
	fun isLocked(group: TeachingGroup): Boolean {
		val teacherId = group.season.teacherId?.takeIf { limitsOn() } ?: return false
		return usage(teacherId).statusOf(group) != GroupPlanStatus.OPEN
	}

	/** Before starting or correcting a session. Those that a student has paid for always take place. */
	fun requireMayTeach(group: TeachingGroup) {
		if (group.paidUntil?.let { it >= Season.today() } != true) requireUnlocked(group)
	}

	/** Before a teacher, but not an admin or center, reads something in a [season]. */
	fun requireMayOpen(season: Season) {
		if (season.status() == SeasonStatus.SAVED && season.teacherId?.let(::canOpenOldSeasons) == false) throw ConflictException(ErrorCode.PLAN_NEEDED)
	}

	fun canOpenOldSeasons(teacherId: UUID): Boolean =
		!limitsOn() || planOf(current(teacherId)).code != PlanCode.FREE || renewUntil(teacherId) != null

	/** The students in the teacher's own [groups], each counted once. Until [renewUntil] nothing is locked, but nobody can be added. */
	private class Usage(val limit: Int?, val groups: List<TeachingGroup>, val renewUntil: LocalDate?) {
		val total get() = count(groups)
		val kept get() = count(groups.filter { it.kept })
		private val isOver get() = limit != null && total > limit
		val hasKeptTooMany get() = isOver && kept > checkNotNull(limit)
		val isRestricted get() = isOver && renewUntil == null
		val mustChoose get() = isRestricted && hasKeptTooMany
		val canChoose get() = mustChoose || (isOver && renewUntil != null)
		val used get() = if (isRestricted && !mustChoose) kept else total

		fun statusOf(group: TeachingGroup) = when {
			!isRestricted || (group.kept && !mustChoose) -> GroupPlanStatus.OPEN
			group.paidUntil?.let { it >= Season.today() } == true -> GroupPlanStatus.FINISHING
			else -> GroupPlanStatus.READ_ONLY
		}

		private fun count(groups: List<TeachingGroup>) = groups.flatMap { it.students }.distinctBy { it.kind to it.studentId }.size
	}

	private fun usage(teacherId: UUID) =
		Usage(planOf(current(teacherId)).maxStudents, groups.findOwnOpen(teacherId, Season.today()), renewUntil(teacherId))

	/** The last day to renew a plan that has just ended. Null when there is a plan, or it ended longer ago. */
	private fun renewUntil(teacherId: UUID): LocalDate? {
		val last = teacherPlans.findFirstByTeacherIdOrderByIdDesc(teacherId)?.takeIf { current(teacherId) == null } ?: return null
		return last.lastDay.plusDays(DAYS_TO_RENEW).takeIf { it >= Season.today() }
	}

	/** The first of the teacher's own that ends later than [after], or that has not ended. */
	private fun seasonFor(teacherId: UUID, after: LocalDate?): Season? =
		seasons.findByTeacherIdOrderByStartDateDesc(teacherId).filter { it.endDate >= Season.today() && (after == null || it.endDate > after) }.minByOrNull { it.startDate }

	private fun current(teacherId: UUID): TeacherPlan? = teacherPlans.findCurrent(teacherId, Season.today())
	private fun planOf(current: TeacherPlan?): Plan = plan(current?.plan ?: PlanCode.FREE)
	private fun plan(code: PlanCode): Plan = all().single { it.code == code }
	private fun all(): List<Plan> = plans.findAll().sortedBy { it.code }
	private fun limitsOn() = settings.findAll().single().limitsOn
	private fun lock(teacherId: UUID) = users.findLockedById(teacherId).orNotFound(ErrorCode.USER_NOT_FOUND)

	/** As precise as the database. */
	private fun now(): Instant = Instant.now().truncatedTo(ChronoUnit.MICROS)

	companion object {
		const val DAYS_TO_RENEW = 7L
	}
}
