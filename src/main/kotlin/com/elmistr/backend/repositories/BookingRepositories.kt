package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Booking
import com.elmistr.backend.entities.Payment
import com.elmistr.backend.entities.Refund
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

interface BookingRepository : JpaRepository<Booking, UUID>, JpaSpecificationExecutor<Booking> {
	@Query("select b.teacher.id from Booking b where b.id = :id")
	fun findTeacherId(id: UUID): UUID?

	/** Of one student with a teacher in a season. The latest first. */
	@Query(
		"""
		select b from Booking b where b.teacher.id = :teacherId and b.season.id = :seasonId
		and (b.childId = :studentId or (b.childId is null and b.user.id = :studentId)) order by b.id desc
		""",
	)
	fun findOfStudent(teacherId: UUID, seasonId: UUID, studentId: UUID): List<Booking>

	/** Whether the student has a seat with a booking, with this teacher or with any. */
	@Query(
		"""
		select count(b) > 0 from Booking b where (:teacherId is null or b.teacher.id = :teacherId) and b.status in (ACCEPTED, CONFIRMED)
		and (b.childId = :studentId or (b.childId is null and b.user.id = :studentId))
		""",
	)
	fun existsRunning(studentId: UUID, teacherId: UUID?): Boolean

	/** Those that had to be paid online before [moment]. */
	@Query("select b.id from Booking b where b.status = ACCEPTED and b.payBy < :moment order by b.payBy")
	fun findUnpaid(moment: Instant): List<UUID>

	/** Seats that are held until parents answer an offer. */
	@Query("select count(b) from Booking b where b.groupId = :groupId and b.status = OFFERED and b.answerBy > :now")
	fun countOffers(groupId: UUID, now: Instant): Long
}

/** With a null `teacherId` or `userId`, sums are those of all teachers or parents. They are null when there is nothing. */
interface PaymentRepository : JpaRepository<Payment, UUID>, JpaSpecificationExecutor<Payment> {
	@Query("select p.teacher.id from Payment p where p.id = :id")
	fun findTeacherId(id: UUID): UUID?

	@Query("select p from Payment p where p.booking.id in :bookingIds order by p.number")
	fun findOfBookings(bookingIds: Collection<UUID>): List<Payment>

	@Query(
		"""
		select sum(p.amount) from Payment p where p.status = PAID and p.paidAt >= :from and p.paidAt < :to
		and (:teacherId is null or p.teacher.id = :teacherId) and (:userId is null or p.user.id = :userId)
		""",
	)
	fun sumPaid(teacherId: UUID?, userId: UUID?, from: Instant, to: Instant): Long?

	@Query(
		"""
		select sum(p.amount) from Payment p where p.status = DUE and p.dueDate >= :from and p.dueDate <= :to
		and (:teacherId is null or p.teacher.id = :teacherId) and (:userId is null or p.user.id = :userId)
		""",
	)
	fun sumDue(teacherId: UUID?, userId: UUID?, from: LocalDate, to: LocalDate): Long?
}

interface RefundRepository : JpaRepository<Refund, UUID>, JpaSpecificationExecutor<Refund> {
	@Query("select r.teacher.id from Refund r where r.id = :id")
	fun findTeacherId(id: UUID): UUID?

	fun findByBookingIdOrderById(bookingId: UUID): List<Refund>

	@Query(
		"""
		select sum(r.amount) from Refund r where r.status <> REFUNDED
		and (:teacherId is null or r.teacher.id = :teacherId) and (:userId is null or r.user.id = :userId)
		""",
	)
	fun sumOpen(teacherId: UUID?, userId: UUID?): Long?

	@Query(
		"""
		select sum(r.amount) from Refund r where r.status = REFUNDED and r.refundedAt >= :from and r.refundedAt < :to
		and (:teacherId is null or r.teacher.id = :teacherId) and (:userId is null or r.user.id = :userId)
		""",
	)
	fun sumRefunded(teacherId: UUID?, userId: UUID?, from: Instant, to: Instant): Long?
}
