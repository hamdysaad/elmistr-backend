package com.elmistr.backend.services

import com.elmistr.backend.enums.App
import com.elmistr.backend.entities.Booking
import com.elmistr.backend.enums.BookingStatus
import com.elmistr.backend.repositories.BookingRepository
import java.time.Instant
import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.entities.Child
import com.elmistr.backend.entities.GroupStudent
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.Student
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.repositories.findByPhone
import com.elmistr.backend.requests.GroupStudentsRequest
import com.elmistr.backend.requests.NewStudentRequest
import com.elmistr.backend.requests.StudentReference
import com.elmistr.backend.requests.UpdateGroupStudentRequest
import com.elmistr.backend.responses.GroupDetailsResponse
import com.elmistr.backend.responses.GroupStudentResponse
import com.elmistr.backend.responses.NewStudentResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.services.codes.InvitationSender
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.core.task.TaskExecutor
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

/** Who is in a teacher's groups. A student is in at most one group of each teacher in a season. */
@Service
class GroupStudentService(
	private val groups: TeachingGroupRepository,
	private val users: UserRepository,
	private val children: ChildRepository,
	private val groupService: TeachingGroupService,
	private val memberships: MembershipService,
	private val userService: UserService,
	private val invitations: InvitationSender,
	private val plans: PlanService,
	private val payments: PaymentService,
	private val bookings: BookingRepository,
	transaction: TransactionTemplate,
	@param:Qualifier("applicationTaskExecutor") private val executor: TaskExecutor,
) : TransactionalService(transaction) {

	/** Someone who is in another group of the season moves here, and keeps how they pay. */
	fun replace(teacherId: UUID, groupId: UUID, request: GroupStudentsRequest): GroupDetailsResponse = inTransaction {
		replace(groupService.findOpen(teacherId, groupId), request) { findOwn(teacherId, it.kind, it.id) }
	}

	/** [find] is for those who are not in it yet, and refuses anyone who may not be added. The teacher must be locked. */
	fun replace(group: TeachingGroup, request: GroupStudentsRequest, find: (StudentReference) -> Student): GroupDetailsResponse {
		val wanted = request.students.toSet()
		plans.adding(group) {
			group.students.filter { seat -> wanted.none { seat.isFor(it.kind, it.id) } }.forEach { leave(group, it) }
			val added = wanted.filter { student -> group.students.none { it.isFor(student.kind, student.id) } }
			added.forEach { take(group, find(it)) }
			if (added.isNotEmpty()) requireSeats(group)
		}
		groups.flush()
		return groupService.details(group)
	}

	/**
	 * Adds a student the teacher knows from outside the app. If the number has no account, one is made that its owner
	 * takes over by signing up. If that account already has a student with this name, it is them. Someone who is already
	 * in a group of this teacher in the season is refused, and nothing changes.
	 *
	 * The answer is the same whether or not the number had an account, because a teacher must not find out who uses the app.
	 */
	fun add(teacherId: UUID, groupId: UUID, request: NewStudentRequest, language: String): NewStudentResponse {
		val phone = Identifiers.phone(request.parentPhone)
		var teacherName = ""
		val response = inTransaction {
			val group = groupService.findOpen(teacherId, groupId)
			val teacher = users.findByIdOrNull(teacherId).orNotFound(ErrorCode.USER_NOT_FOUND)
			// Before anyone is invited: a teacher under review may only prepare their groups.
			if (teacher.status != UserStatus.ACTIVE) throw ConflictException(ErrorCode.TEACHER_NOT_ACTIVE)
			teacherName = teacher.fullName
			val parent = users.findByPhone(phone, App.USER) ?: userService.invite(phone)
			if (parent.status != UserStatus.ACTIVE || RoleName.USER !in parent.roleNames() || parent.isPrivileged()) {
				throw ConflictException(ErrorCode.PARENT_NOT_ALLOWED)
			}
			val student = findOrCreate(parent, group, request)
			val (kind, id) = if (student is Child) StudentKind.CHILD to student.requireId() else StudentKind.USER to parent.requireId()
			// Adding them again would change how they pay, or move them, without the teacher knowing.
			group.season.groupsOf(teacherId).find { other -> other.students.any { it.isFor(kind, id) } }
				?.let { throw ConflictException(ErrorCode.STUDENT_IN_GROUP, it.name) }
			memberships.addTeacher(teacherId, kind, id, teacherId)
			val seat = plans.adding(group) { take(group, student).also { requireSeats(group) } }
			seat.pay(request.paysFor, request.paidInCash ?: false, Season.today())
			groups.flush()
			val price = groupService.priceOf(group)
			NewStudentResponse(seat.toResponse(price), invitations.canInvite, group.toResponse(price))
		}
		// After the change is saved, so nobody is invited to something that failed.
		if (invitations.canInvite) executor.execute { invitations.invite(phone, teacherName, response.student.fullName, language) }
		return response
	}

	fun update(teacherId: UUID, groupId: UUID, kind: StudentKind, id: UUID, request: UpdateGroupStudentRequest): GroupStudentResponse = inTransaction {
		update(groupService.findOpen(teacherId, groupId), kind, id, request)
	}

	fun update(group: TeachingGroup, kind: StudentKind, id: UUID, request: UpdateGroupStudentRequest): GroupStudentResponse {
		val seat = group.students.find { it.isFor(kind, id) }.orNotFound(ErrorCode.NOT_YOUR_STUDENT)
		payments.requireNoBooking(group, id)
		seat.pay(request.paysFor ?: seat.paysFor, request.paidInCash ?: seat.paidInCash, Season.today())
		return seat.toResponse(groupService.priceOf(group))
	}

	/** They only leave the group, and stay a student of the teacher. */
	fun remove(teacherId: UUID, groupId: UUID, kind: StudentKind, id: UUID) {
		inTransaction {
			val group = groupService.findOpen(teacherId, groupId)
			leave(group, group.students.find { it.isFor(kind, id) }.orNotFound(ErrorCode.NOT_YOUR_STUDENT))
		}
	}

	/** For a booking, whose [Booking.status] must already be past waiting. The teacher must be locked. */
	fun join(group: TeachingGroup, booking: Booking) {
		val student: Student = booking.childId?.let { children.findSharedById(it).orNotFound(ErrorCode.CHILD_NOT_FOUND) } ?: booking.user
		memberships.addTeacher(group.teacher.requireId(), booking.kind, booking.studentId, group.teacher.requireId())
		plans.adding(group) {
			if (group.students.none { it.isFor(booking.kind, booking.studentId) }) {
				take(group, student)
				requireSeats(group)
			}
		}
		groups.flush()
	}

	/** Also closes the booking of the student. */
	fun leave(group: TeachingGroup, seat: GroupStudent, status: BookingStatus = BookingStatus.ENDED) {
		payments.studentLeft(group, seat.studentId, status)
		group.students.remove(seat)
	}

	private fun findOwn(teacherId: UUID, kind: StudentKind, id: UUID): Student {
		val student: Student? = if (kind == StudentKind.CHILD) children.findSharedById(id) else users.findByIdOrNull(id)
		return student?.takeIf { found -> found.teachers.any { it.id == teacherId } }.orNotFound(ErrorCode.NOT_YOUR_STUDENT)
	}

	private fun findOrCreate(parent: User, group: TeachingGroup, request: NewStudentRequest): Student {
		val name = Identifiers.name("${request.firstName} ${request.lastName}")
		return children.findByUserIdOrderById(parent.requireId()).find { Identifiers.name(it.fullName) == name }
			?: parent.takeIf { Identifiers.name(it.fullName) == name }
			?: children.saveAndFlush(Child(parent.requireId(), request.firstName.trim(), request.lastName.trim(), group.grade, schoolType = null))
	}

	private fun take(group: TeachingGroup, student: Student): GroupStudent {
		val seat = GroupStudent(group, student as? User, student as? Child)
		if (!groupService.fits(seat.studentGrade, group.grade)) throw ConflictException(ErrorCode.STUDENT_OTHER_GRADE)
		for (other in group.season.groupsOf(group.teacher.requireId())) if (other !== group) {
			val left = other.students.find { it.isFor(seat.kind, seat.studentId) } ?: continue
			plans.requireUnlocked(other)
			payments.studentMoves(other, group, seat.studentId)
			seat.paysFor = left.paysFor
			seat.paidInCash = left.paidInCash
			seat.paidUntil = left.paidUntil
			other.students.remove(left)
		}
		group.students += seat
		return seat
	}

	private fun requireSeats(group: TeachingGroup) {
		// A seat that is offered to a parent is kept until they answer.
		if (group.students.size + bookings.countOffers(group.requireId(), Instant.now()) > group.seats) throw ConflictException(ErrorCode.GROUP_FULL)
	}
}
