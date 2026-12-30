package com.elmistr.backend.services

import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.Student
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.CenterRepository
import com.elmistr.backend.repositories.ChildRepository
import com.elmistr.backend.repositories.GroupSlotRepository
import com.elmistr.backend.repositories.SeasonRepository
import com.elmistr.backend.repositories.TeachingGroupRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.CreateCenterGroupRequest
import com.elmistr.backend.requests.CreateSeasonRequest
import com.elmistr.backend.requests.CreateSlotsRequest
import com.elmistr.backend.requests.SlotRequest
import com.elmistr.backend.requests.GroupStudentsRequest
import com.elmistr.backend.requests.StudentReference
import com.elmistr.backend.requests.UpdateCenterGroupRequest
import com.elmistr.backend.requests.UpdateGroupStudentRequest
import com.elmistr.backend.requests.UpdateSeasonRequest
import com.elmistr.backend.responses.GroupDetailsResponse
import com.elmistr.backend.responses.GroupResponse
import com.elmistr.backend.responses.GroupStudentResponse
import com.elmistr.backend.responses.SeasonDetailsResponse
import com.elmistr.backend.responses.SeasonResponse
import com.elmistr.backend.responses.SeasonSlotResponse
import com.elmistr.backend.responses.toResponse
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

/**
 * The seasons of a center, with groups that its teachers teach there. The teachers give the lessons but cannot change the
 * groups. Every change locks the center and then the teachers, and must see what others saved while it waited, so it reads
 * only committed data instead of that of when it started.
 */
@Service
class CenterSeasonService(
	private val seasons: SeasonRepository,
	private val groups: TeachingGroupRepository,
	private val users: UserRepository,
	private val children: ChildRepository,
	private val centers: CenterRepository,
	private val seasonService: SeasonService,
	private val groupService: TeachingGroupService,
	private val groupStudents: GroupStudentService,
	private val slotService: SlotService,
	private val slots: GroupSlotRepository,
	private val memberships: MembershipService,
	transactions: PlatformTransactionManager,
) : TransactionalService(TransactionTemplate(transactions).apply { isolationLevel = TransactionDefinition.ISOLATION_READ_COMMITTED }) {

	/** The center that this person signs in for. */
	fun centerOf(userId: UUID): UUID = inTransaction { users.findByIdOrNull(userId)?.managedCenterId.orNotFound(ErrorCode.CENTER_NOT_FOUND) }

	fun list(centerId: UUID): List<SeasonResponse> = inTransaction {
		seasons.findByCenterIdOrderByStartDateDesc(requireCenter(centerId)).map { it.toResponse() }
	}

	fun get(centerId: UUID, id: UUID): SeasonDetailsResponse = inTransaction {
		val season = find(centerId, id)
		seasonService.details(season, season.groups, groupService::priceOf)
	}

	fun create(centerId: UUID, request: CreateSeasonRequest): SeasonResponse = inTransaction {
		seasonService.lockCenter(centerId)
		seasonService.add(Season(null, request.startDate, request.endDate, centers.findByIdOrNull(centerId).orNotFound(ErrorCode.CENTER_NOT_FOUND)))
	}

	fun update(centerId: UUID, id: UUID, request: UpdateSeasonRequest): SeasonResponse = inTransaction {
		seasonService.lockCenter(centerId)
		groups.findTeacherIds(id).sorted().forEach(seasonService::lock)
		seasonService.change(findOpen(centerId, id), request)
	}

	fun delete(centerId: UUID, id: UUID): Unit = inTransaction { seasonService.remove(findOpen(lock(centerId), id)) }

	/** Any that meets at the center, also in a teacher's own season. */
	fun group(centerId: UUID, id: UUID): GroupDetailsResponse = inTransaction {
		groupService.details(groups.findAt(id, centerId).orNotFound(ErrorCode.GROUP_NOT_FOUND), centerId)
	}

	fun slots(centerId: UUID, seasonId: UUID): List<SeasonSlotResponse> = inTransaction { slotService.list(find(centerId, seasonId)) }

	fun addSlots(centerId: UUID, seasonId: UUID, request: CreateSlotsRequest): List<SeasonSlotResponse> = inTransaction {
		slotService.add(findOpen(lock(centerId), seasonId), request)
	}

	fun updateSlot(centerId: UUID, id: UUID, request: SlotRequest): SeasonSlotResponse = inTransaction { slotService.change(findOpenSlot(centerId, id), request) }

	fun deleteSlot(centerId: UUID, id: UUID): Unit = inTransaction { slotService.delete(findOpenSlot(centerId, id)) }

	/** The teacher must teach at the center, so what they do elsewhere does not matter. */
	fun createGroup(centerId: UUID, seasonId: UUID, request: CreateCenterGroupRequest): GroupResponse = inTransaction {
		seasonService.lockCenter(centerId)
		val teacher = users.findLockedById(request.teacherId)?.takeIf { user -> RoleName.TEACHER in user.roleNames() && user.centers.any { it.id == centerId } }
			.orNotFound(ErrorCode.USER_NOT_FOUND)
		if (teacher.status != UserStatus.ACTIVE) throw ConflictException(ErrorCode.TEACHER_NOT_ACTIVE)
		val season = findOpen(centerId, seasonId)
		groupService.add(TeachingGroup(season, teacher, request.name.trim(), request.grade, TeachingPlace.CENTER, season.center, request.seats), request.slotIds)
	}

	fun updateGroup(centerId: UUID, id: UUID, request: UpdateCenterGroupRequest): GroupResponse = inTransaction {
		groupService.change(findOpenGroup(lock(centerId), id), request.name, request.grade, request.seats, request.slotIds)
	}

	fun deleteGroup(centerId: UUID, id: UUID): Unit = inTransaction { groupService.remove(findOpenGroup(lock(centerId), id)) }

	/** Only students of the center can be added. They also become students of the teacher. */
	fun replaceStudents(actorId: UUID, centerId: UUID, id: UUID, request: GroupStudentsRequest): GroupDetailsResponse = inTransaction {
		seasonService.lockCenter(centerId)
		val group = findOpenGroup(centerId, id)
		groupStudents.replace(group, request) { student ->
			findStudent(centerId, student).also { memberships.addTeacher(actorId, student.kind, student.id, group.teacher.requireId()) }
		}
	}

	fun updateStudent(centerId: UUID, groupId: UUID, kind: StudentKind, id: UUID, request: UpdateGroupStudentRequest): GroupStudentResponse = inTransaction {
		groupStudents.update(findOpenGroup(lock(centerId), groupId), kind, id, request)
	}

	private fun findStudent(centerId: UUID, student: StudentReference): Student {
		val found: Student? = if (student.kind == StudentKind.CHILD) children.findSharedById(student.id) else users.findByIdOrNull(student.id)
		return found?.takeIf { it.studyCenters.any { center -> center.id == centerId } }.orNotFound(ErrorCode.STUDENT_NOT_FOUND)
	}

	private fun find(centerId: UUID, id: UUID): Season = seasons.findByIdAndCenterId(id, centerId).orNotFound(ErrorCode.SEASON_NOT_FOUND)
	private fun findOpen(centerId: UUID, id: UUID): Season = find(centerId, id).also(seasonService::requireOpen)

	/** Also locks its teacher. */
	private fun findOpenGroup(centerId: UUID, id: UUID): TeachingGroup {
		seasonService.lock(groups.findTeacherId(id, centerId).orNotFound(ErrorCode.GROUP_NOT_FOUND))
		return groups.findOfCenter(id, centerId).orNotFound(ErrorCode.GROUP_NOT_FOUND).also { seasonService.requireOpen(it.season) }
	}

	/** Also locks the teacher of the group that has it. */
	private fun findOpenSlot(centerId: UUID, id: UUID): GroupSlot {
		val slot = slotService.requireOpen(slots.findOfCenter(id, lock(centerId)))
		slotService.groupOf(slot)?.let { seasonService.lock(it.teacher.requireId()) }
		return slot
	}

	private fun lock(centerId: UUID): UUID = centerId.also(seasonService::lockCenter)
	private fun requireCenter(id: UUID): UUID = if (centers.existsById(id)) id else throw NotFoundException(ErrorCode.CENTER_NOT_FOUND)
}
