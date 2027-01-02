package com.elmistr.backend.responses

import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.BookingStatus
import com.elmistr.backend.enums.DeclineReason
import com.elmistr.backend.enums.PaidWith
import com.elmistr.backend.enums.PaymentStatus
import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.enums.PlanPeriod
import com.elmistr.backend.enums.RefundMethod
import com.elmistr.backend.enums.RefundStatus
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import com.elmistr.backend.enums.StoreType

data class PersonOption(val id: UUID, val fullName: String)

data class BookingStudent(val kind: StudentKind, val id: UUID, val fullName: String, val grade: String?)

/** What a parent can ask a teacher for. */
data class BookingOptionsResponse(
	val teacher: PersonOption,
	@field:Schema(description = "When false, only students who already learn with the teacher can book")
	val takingNewStudents: Boolean,
	@field:Schema(description = "Those for the grade of the student, also full ones, in seasons that have not ended")
	val groups: List<BookableGroup>,
	@field:Schema(description = "Times without a group")
	val freeSlots: List<BookableSlot>,
	@field:Schema(description = "EGP for one session, for the grade of the student. All grades when it is not known")
	val prices: List<PriceResponse>,
	@field:Schema(description = "How this teacher can be paid now")
	val payWith: List<PaidWith>,
)

data class BookableGroup(
	val id: UUID,
	val name: String,
	val grade: String,
	val place: TeachingPlace,
	val center: GroupCenter?,
	val slots: List<SlotResponse>,
	val seatsLeft: Int,
	@field:Schema(description = "Of its season")
	val endDate: LocalDate,
)

data class BookableSlot(val slot: SlotResponse, val seasonId: UUID, val endDate: LocalDate)

/** What a booking would be if it started tomorrow. */
data class BookingQuoteResponse(val sessions: Int, val price: Int, val total: Int, val payments: List<PlannedPayment>)

data class PlannedPayment(val number: Int, val sessions: Int, val amount: Int, val firstDate: LocalDate, val lastDate: LocalDate, val dueDate: LocalDate)

/** Amounts are in EGP. */
data class BookingResponse(
	val id: UUID,
	val status: BookingStatus,
	val teacher: PersonOption,
	@field:Schema(description = "Who asked and pays. The same person as the student when that is a `USER`")
	val parent: PersonOption,
	val student: BookingStudent,
	@field:Schema(description = "Null while the teacher has not chosen one")
	val group: GroupOption?,
	val place: TeachingPlace,
	@field:Schema(description = "Of the group, or those that were asked for")
	val slots: List<SlotResponse>,
	val length: BookingLength,
	val sessions: Int,
	@field:Schema(description = "Of one session")
	val price: Int,
	val total: Int,
	@field:Schema(description = "Only when the teacher offered something else")
	val asked: AskedFor?,
	@field:Schema(description = "The teacher's home or another place. Parents get it after the first payment, and it is null until then")
	val address: String?,
	val note: String?,
	val createdAt: Instant,
	@field:Schema(description = "Until when the teacher can answer while it is `WAITING`, or the parent while it is `OFFERED`")
	val answerBy: Instant,
	val closedAt: Instant?,
	val declineReason: DeclineReason?,
	val message: String?,
	@field:Schema(description = "What the teacher suggested when declining")
	val suggestedGroup: BookableGroup?,
	@field:Schema(description = "Of the lessons. Null until it is accepted")
	val firstDate: LocalDate?,
	val lastDate: LocalDate?,
	val paid: Int,
	@field:Schema(description = "What is still to be paid, also later")
	val notPaid: Int,
	@field:Schema(description = "The next payment is late")
	val late: Boolean,
	val payWith: PaidWith,
	@field:Schema(description = "Until when the first payment must be made, or the seat is free again. Only for `ONLINE` while it is `ACCEPTED`")
	val payBy: Instant?,
	@field:Schema(description = "Its season. The teacher can only offer another group of the same one")
	val seasonId: UUID,
)

data class AskedFor(val place: TeachingPlace, val slots: List<SlotResponse>, val sessions: Int, val price: Int, val total: Int)

data class BookingDetailsResponse(
	val booking: BookingResponse,
	val payments: List<PaymentResponse>,
	val refunds: List<RefundResponse>,
	@field:Schema(description = "Paid sessions that the student missed and that no payment can be reduced for. They are refunded when the student leaves the group")
	val unusedSessions: Int,
)

/** Amounts are in EGP. */
data class PaymentResponse(
	val id: UUID,
	val bookingId: UUID,
	val teacher: PersonOption,
	val parent: PersonOption,
	val student: PersonOption,
	val group: GroupOption?,
	@field:Schema(description = "Its place among the payments of the booking, from 1")
	val number: Int,
	val sessions: Int,
	@field:Schema(description = "Sessions missed before, which are taken off")
	val missed: Int,
	val price: Int,
	val amount: Int,
	@field:Schema(description = "Of the lessons it is for")
	val firstDate: LocalDate,
	val lastDate: LocalDate,
	val dueDate: LocalDate,
	@field:Schema(description = "After it the teacher can free the seat")
	val seatKeptUntil: LocalDate,
	val status: PaymentStatus,
	val method: PaidWith,
	val paidAt: Instant?,
	@field:Schema(description = "Who said that the money arrived. Null when it was paid online")
	val markedBy: PersonOption?,
	@field:Schema(description = "Only when it was paid online")
	val online: PaidOnline?,
)

data class RefundResponse(
	val id: UUID,
	val bookingId: UUID,
	val teacher: PersonOption,
	val parent: PersonOption,
	val student: PersonOption,
	val sessions: Int,
	val amount: Int,
	val status: RefundStatus,
	val method: RefundMethod?,
	val createdAt: Instant,
	val refundedAt: Instant?,
)

/** In EGP. */
data class MoneyResponse(
	@field:Schema(description = "Between `from` and `to`, or ever")
	val received: Long,
	@field:Schema(description = "Due today or before")
	val notPaid: Long,
	@field:Schema(description = "Due later")
	val upcoming: Long,
	@field:Schema(description = "Not refunded yet, or the parent says it did not arrive")
	val toRefund: Long,
	@field:Schema(description = "Between `from` and `to`, or ever. It is not taken off `received`")
	val refunded: Long,
)

enum class SubscriptionState { ACTIVE, ENDING, ENDED, EXPIRED, FREE }

/** A plan that ended more than 7 days ago. */
data class ExpiredPlanResponse(val plan: PlanCode, val period: PlanPeriod, val endDate: LocalDate)

/** The plan of one teacher, for admins. */
data class SubscriptionResponse(
	val teacher: PersonOption,
	val plan: PlanCode,
	@field:Schema(description = "`ENDING` in the last 7 days of a plan, `ENDED` in the 7 days to renew, and `EXPIRED` after them. `FREE` when there never was another plan")
	val state: SubscriptionState,
	@field:Schema(description = "This and the three below are null on the free plan")
	val period: PlanPeriod?,
	val startDate: LocalDate?,
	val endDate: LocalDate?,
	val price: Int?,
	@field:Schema(description = "Where it was bought. Null when an admin gave it")
	val store: StoreType?,
	@field:Schema(description = "Whether the store takes the next month by itself. It is then not `ENDING`")
	val renews: Boolean,
	@field:Schema(description = "Only while it is `ENDED`: which plan it was, and the last day to renew")
	val ended: EndedPlanResponse?,
	@field:Schema(description = "Only while it is `EXPIRED`: which plan it was. An admin can still renew it")
	val expired: ExpiredPlanResponse?,
	val studentCount: Int,
	@field:Schema(description = "Null when there is no limit")
	val maxStudents: Int?,
)
