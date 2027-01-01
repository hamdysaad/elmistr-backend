package com.elmistr.backend.services

import com.elmistr.backend.entities.Student
import com.elmistr.backend.entities.Season
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.BookingRepository
import com.elmistr.backend.repositories.CenterRepository
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.GroupStudentRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.repositories.getId
import com.elmistr.backend.responses.MembershipsResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.StudentResponse
import com.elmistr.backend.responses.toMemberships
import com.elmistr.backend.responses.toResponse
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Sort
import org.springframework.data.repository.findByIdOrNull
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Which teachers and centers users and their children learn with. Each can have many.
 *
 * Admins change these, and teachers add the new students of their groups. Joining from the apps is not built yet.
 */
@Service
@Transactional
class MembershipService(
	private val users: UserRepository,
	private val children: ChildRepository,
	private val centers: CenterRepository,
	private val groupStudents: GroupStudentRepository,
	private val bookings: BookingRepository,
	private val userService: UserService,
	private val jdbc: JdbcClient,
) : BaseService() {

	@Transactional(readOnly = true)
	fun ofUser(id: UUID): MembershipsResponse = users.findByIdOrNull(id).orNotFound(ErrorCode.USER_NOT_FOUND).toMemberships()

	@Transactional(readOnly = true)
	fun ofChild(id: UUID): MembershipsResponse = children.findByIdOrNull(id).orNotFound(ErrorCode.CHILD_NOT_FOUND).toMemberships()

	/** Another user's child is "not found". */
	@Transactional(readOnly = true)
	fun ofOwnChild(userId: UUID, id: UUID): MembershipsResponse =
		children.findByIdAndUserId(id, userId).orNotFound(ErrorCode.CHILD_NOT_FOUND).toMemberships()

	/** Adding one twice changes nothing, even if the teacher has been suspended since. */
	fun addTeacher(actorId: UUID, kind: StudentKind, studentId: UUID, teacherId: UUID) {
		val student = lock(actorId, kind, studentId)
		val teacher = users.findByIdOrNull(teacherId).orNotFound(ErrorCode.USER_NOT_FOUND)
		if (teacher in student.teachers) return
		if (RoleName.TEACHER !in teacher.roleNames()) throw ConflictException(ErrorCode.NOT_A_TEACHER)
		if (teacher.status != UserStatus.ACTIVE) throw ConflictException(ErrorCode.TEACHER_NOT_ACTIVE)
		student.teachers += teacher
		student.touch()
	}

	/** Also takes them out of the groups of that teacher, except in seasons that have ended. The records of the groups stay. */
	fun removeTeacher(actorId: UUID, kind: StudentKind, studentId: UUID, teacherId: UUID) {
		val student = lock(actorId, kind, studentId)
		if (student.teachers.none { it.id == teacherId }) return
		// Someone has to look at the money first.
		if (bookings.existsRunning(studentId, teacherId)) throw ConflictException(ErrorCode.STUDENT_HAS_BOOKING)
		student.teachers.removeIf { it.id == teacherId }
		student.touch()
		val today = Season.today()
		groupStudents.deleteAll(
			if (kind == StudentKind.USER) groupStudents.findOpenOfUser(studentId, teacherId, today) else groupStudents.findOpenOfChild(studentId, teacherId, today),
		)
	}

	fun addCenter(actorId: UUID, kind: StudentKind, studentId: UUID, centerId: UUID) {
		val student = lock(actorId, kind, studentId)
		val center = centers.findSharedByIdIn(setOf(centerId)).singleOrNull().orNotFound(ErrorCode.CENTER_NOT_FOUND)
		if (center in student.studyCenters) return
		if (!center.active) throw BadRequestException(ErrorCode.INVALID_CENTER)
		student.studyCenters += center
		student.touch()
	}

	/** Also takes them out of the groups in the center's own seasons, except in those that have ended. */
	fun removeCenter(actorId: UUID, kind: StudentKind, studentId: UUID, centerId: UUID) {
		val student = lock(actorId, kind, studentId)
		if (!student.studyCenters.removeIf { it.id == centerId }) return
		student.touch()
		groupStudents.deleteAll(groupStudents.findOpenOfCenter(studentId, centerId, Season.today()))
	}

	@Transactional(readOnly = true)
	fun studentsOfTeacher(id: UUID, search: String?, grade: String?, page: Int, size: Int): PageResponse<StudentResponse> {
		if (!users.existsById(id)) throw NotFoundException(ErrorCode.USER_NOT_FOUND)
		return students("teachers", "teacher_id", id, page, size, search, grade = grade)
	}

	@Transactional(readOnly = true)
	fun studentsOfCenter(id: UUID, search: String?, grade: String?, page: Int, size: Int): PageResponse<StudentResponse> {
		if (!centers.existsById(id)) throw NotFoundException(ErrorCode.CENTER_NOT_FOUND)
		return students("centers", "center_id", id, page, size, search, grade = grade)
	}

	/** Its own, and those in groups that meet there until their season ends. With [teacherId], only the ones of that teacher. */
	@Transactional(readOnly = true)
	fun studentsAtCenter(id: UUID, page: Int, size: Int, search: String? = null, sort: String? = null, teacherId: UUID? = null): PageResponse<StudentResponse> =
		students("centers", "center_id", id, page, size, search, sort, teacherId, withGroups = true)

	/** How many [studentsAtCenter] lists. */
	@Transactional(readOnly = true)
	fun countAtCenter(id: UUID): Long = studentsAtCenter(id, 0, 1).totalItems

	/** Locks the user, also for their child, so the same change made twice at once cannot fail. */
	private fun lock(actorId: UUID, kind: StudentKind, id: UUID): Student {
		val child = if (kind == StudentKind.CHILD) children.findByIdOrNull(id).orNotFound(ErrorCode.CHILD_NOT_FOUND) else null
		val user = users.findLockedById(child?.userId ?: id).orNotFound(ErrorCode.USER_NOT_FOUND)
		userService.requireMayEdit(actorId, user)
		if (child == null && RoleName.USER !in user.roleNames()) throw ConflictException(ErrorCode.NOT_A_USER)
		// Again, now that nobody else can delete the child.
		return if (child == null) user else children.findSharedById(id).orNotFound(ErrorCode.CHILD_NOT_FOUND)
	}

	/** Those of the teacher or center that this person signs in for. */
	@Transactional(readOnly = true)
	fun ownStudents(userId: UUID, search: String?, page: Int, size: Int, sort: String?): PageResponse<StudentResponse> {
		val user = users.findByIdOrNull(userId).orNotFound(ErrorCode.USER_NOT_FOUND)
		if (RoleName.CENTER !in user.roleNames()) return students("teachers", "teacher_id", userId, page, size, search, sort, isOwn = true)
		return studentsAtCenter(user.managedCenterId.orNotFound(ErrorCode.CENTER_NOT_FOUND), page, size, search, sort)
	}

	/**
	 * Users and children in one list, in order of name. [target] and [column] are never sent by a caller.
	 * [withGroups] is only for a center, and those it adds come without the name of who manages them. With [isOwn] it is for
	 * the teacher, who does not see every parent: see [com.elmistr.backend.entities.Child.hidesParentFrom].
	 */
	private fun students(
		target: String, column: String, id: UUID, page: Int, size: Int, search: String? = null, sort: String? = null, teacherId: UUID? = null,
		withGroups: Boolean = false, isOwn: Boolean = false, grade: String? = null,
	): PageResponse<StudentResponse> {
		val pageable = pageOf(page, size, sort, listOf("name", "grade").associateWith { listOf(it) }, Sort.by("name", "kind"))
		// Safe inside the query, because only the names above get this far.
		val order = (pageable.sort.toList() + Sort.Order.asc("kind")).distinctBy { it.property }.joinToString { "${it.property} ${it.direction}" }
		fun alsoWith(kind: String) =
			if (teacherId == null) "" else "and exists (select 1 from ${kind}_teachers t where t.${kind}_id = m.${kind}_id and t.teacher_id = :teacher)"
		fun inGroups(kind: String) = if (!withGroups) "" else """
			union all
			select gs.${kind}_id, 0 from group_students gs
			join teaching_groups g on g.id = gs.group_id join seasons ts on ts.id = g.season_id
			where g.center_id = :id and gs.left_at is null and ts.end_date >= :today and gs.${kind}_id is not null ${if (teacherId == null) "" else "and g.teacher_id = :teacher"}
		"""
		// Everyone once, also when they are in several groups.
		fun members(kind: String) = """
			(select student_id, max(is_own) as is_own from (
				select m.${kind}_id as student_id, 1 as is_own from ${kind}_$target m where m.$column = :id ${alsoWith(kind)} ${inGroups(kind)}
			) a group by student_id) m
		"""
		val name = "trim(concat(u.first_name, ' ', u.last_name))"
		val manager = if (isOwn) "case when c.created_by = :id and c.school_type is null then null else $name end" else name
		val matching = """
			from (
				select 'USER' as kind, u.id as id, trim(concat(u.first_name, ' ', u.last_name)) as name, u.grade as grade, null as managed_by, m.is_own as is_own
				from ${members("user")} join users u on u.id = m.student_id
				union all
				select 'CHILD', c.id, trim(concat(c.first_name, ' ', c.last_name)), c.grade, $manager, m.is_own
				from ${members("child")} join children c on c.id = m.student_id and c.deleted_at is null join users u on u.id = c.user_id
			) s where locate(:search, lower(name)) > 0 ${if (grade.isNullOrBlank()) "" else "and grade = :grade"}
		"""
		val text = search.orEmpty().trim().lowercase()
		val params = mapOf("id" to id.toString(), "search" to text, "today" to Season.today()) + (teacherId?.let { mapOf("teacher" to it.toString()) } ?: emptyMap()) + ("grade" to grade)
		val total = jdbc.sql("select count(*) $matching").params(params).query(Long::class.java).single()
		val found = jdbc.sql("select * $matching order by $order limit :size offset :offset")
			.params(params).param("size", size).param("offset", pageable.offset).query { row, _ ->
				val managedBy = row.getString("managed_by")?.takeIf { it.isNotEmpty() && row.getInt("is_own") == 1 }
				StudentResponse(StudentKind.valueOf(row.getString("kind")), row.getId("id"), row.getString("name"), row.getString("grade"), managedBy)
			}.list()
		return PageImpl(found, pageable, total).toResponse()
	}
}
