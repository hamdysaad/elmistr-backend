package com.elmistr.backend.responses

import com.elmistr.backend.entities.Plan
import com.elmistr.backend.enums.GroupPlanStatus
import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.enums.PlanPeriod
import com.elmistr.backend.enums.StoreType
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Prices are in EGP. */
data class PlanResponse(
	val code: PlanCode,
	/** Null when there is no limit. */
	val maxStudents: Int?,
	val monthlyPrice: Int,
	val seasonPrice: Int,
)

data class PlanSettingsResponse(
	/** While it is false, every teacher can do everything, whatever their plan. */
	val limitsOn: Boolean,
	/** From the smallest to the biggest. */
	val plans: List<PlanResponse>,
)

data class TeacherPlanResponse(
	/** While it is false nothing is refused, so the app does not need to show the plan. */
	val limitsOn: Boolean,
	val plan: PlanResponse,
	/** This and the three below are null on the free plan. */
	val period: PlanPeriod?,
	val startDate: LocalDate?,
	/** The last day of the plan. */
	val endDate: LocalDate?,
	/** What it cost on the day it was given. */
	val price: Int?,
	/** Where it was bought. Null when an admin gave it. */
	val store: StoreType?,
	/** Whether the store takes the next month by itself, around `endDate`. It can only be cancelled in the store. */
	val renews: Boolean,
	/** In the teacher's own seasons that have not ended, each once. After choosing groups to keep, only those in them. */
	val studentCount: Int,
	/** How many can still be added. Null when there is no limit. */
	val studentsLeft: Int?,
	/** False on the free plan. Seasons that have ended are then in the list, but cannot be opened. */
	val canOpenOldSeasons: Boolean,
	/** True when there are too many students and the teacher has not said which groups to keep. Until then none are open. */
	val mustChooseGroups: Boolean,
	/** Also true during the days to renew. The choice then only counts after them, and can be changed. */
	val canChooseGroups: Boolean,
	/** Only during the 7 days to renew. Everything still works then, except adding students. */
	val ended: EndedPlanResponse?,
	/** Those that count. */
	val groups: List<PlanGroupResponse>,
)

data class EndedPlanResponse(
	val plan: PlanCode,
	val period: PlanPeriod,
	/** Its last day. */
	val endDate: LocalDate,
	/** The last day to renew. After it only the groups that the teacher keeps stay open. */
	val renewUntil: LocalDate,
)

data class PlanGroupResponse(
	val id: UUID,
	val name: String,
	val studentCount: Int,
	/** `FINISHING` and `READ_ONLY` until the teacher has a bigger plan. */
	val status: GroupPlanStatus,
	/** Whether the teacher keeps it. It only matters while there are too many students. */
	val kept: Boolean,
	/** The last day that any of its students has paid for. Null when nothing is paid. */
	val paidUntil: LocalDate?,
)

data class PlanChoiceResponse(
	val code: PlanCode,
	/** Null when there is no limit. */
	val maxStudents: Int?,
	val monthlyPrice: Int,
	val seasonPrice: Int,
	/** What a season costs less than its months. Null without a season to pay for. */
	val seasonSaving: Int?,
	/** What is left to pay to move to it now: only the difference when the current plan is for the same period. */
	val monthlyDue: Int,
	val seasonDue: Int,
	/** Whether it is bigger than the current one. A smaller one can be chosen when that ends. */
	val bigger: Boolean,
	/** What to buy in the store for a month. Null when that is not possible now. */
	val monthProduct: String?,
	/** The same for the season. While a month renews it has to be cancelled first. */
	val seasonProduct: String?,
)

/** For admins. */
data class TeacherPlanDetailsResponse(
	val current: TeacherPlanResponse,
	/** The latest first, also the current one. */
	val history: List<PlanHistoryResponse>,
	/** What renewing gives. Null while there is a plan, or when there never was one. */
	val renewal: PlanRenewalResponse?,
)

/** The last plan again, from today. */
data class PlanRenewalResponse(
	val plan: PlanCode,
	val period: PlanPeriod,
	/** The last day of the plan that ended. */
	val endedOn: LocalDate,
	/** What the teacher pays in cash, in EGP. It is the price of now. */
	val price: Int,
	/** Null when it was for a season and the teacher has no season now. It cannot be renewed then. */
	val endDate: LocalDate?,
)

data class CashPaymentResponse(val amount: BigDecimal, val receivedAt: Instant)

data class PlanHistoryResponse(
	val id: UUID,
	val plan: PlanCode,
	val period: PlanPeriod,
	val price: Int,
	val startDate: LocalDate,
	val endDate: LocalDate,
	/** When it was ended early, or replaced by another. */
	val stoppedAt: Instant?,
	/** Null when it was bought in a store. */
	val givenBy: AuditPerson?,
	val store: StoreType?,
	/** Only when it was renewed for cash. `givenBy` is the admin who received it. */
	val cash: CashPaymentResponse?,
)

fun Plan.toResponse() = PlanResponse(code, maxStudents, monthlyPrice, seasonPrice)
