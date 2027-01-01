package com.elmistr.backend.services

import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.ParentRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.ParentResponse
import com.elmistr.backend.responses.toOwnParent
import com.elmistr.backend.responses.toParent
import com.elmistr.backend.responses.toResponse
import org.springframework.data.domain.Sort
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** The users who have children, with those children. */
@Service
@Transactional(readOnly = true)
class ParentService(private val parents: ParentRepository, private val users: UserRepository) : BaseService() {

	/** For admins. With [teacherId], only the parents of children who learn with that teacher, and only those children. */
	fun search(teacherId: UUID?, search: String?, page: Int, size: Int, sort: String?): PageResponse<ParentResponse> {
		if (teacherId != null && !users.existsById(teacherId)) throw NotFoundException(ErrorCode.USER_NOT_FOUND)
		val found = parents.search(teacherId, null, textOf(search), own = false, byEmail = true, byPhone = true, pageOf(page, size, sort, SORTABLE, NEWEST_FIRST))
		val children = parents.childrenOf(found.map { it.requireId() }.toList(), teacherId, null).groupBy { it.userId }
		return found.map { it.toParent(children.getValue(it.requireId())) }.toResponse()
	}

	/** Of the students of the teacher or center that this person signs in for. Not in order of name, which would tell something about a hidden one. */
	fun ofOwnStudents(userId: UUID, search: String?, page: Int, size: Int): PageResponse<ParentResponse> {
		val user = users.findByIdOrNull(userId).orNotFound(ErrorCode.USER_NOT_FOUND)
		val isCenter = RoleName.CENTER in user.roleNames()
		val teacherId = userId.takeUnless { isCenter }
		val centerId = if (isCenter) user.managedCenterId.orNotFound(ErrorCode.CENTER_NOT_FOUND) else null
		val found = parents.search(teacherId, centerId, textOf(search), own = !isCenter, byEmail = false, byPhone = !isCenter, pageOf(page, size, null, SORTABLE, NEWEST_FIRST))
		val children = parents.childrenOf(found.map { it.requireId() }.toList(), teacherId, centerId).groupBy { it.userId }
		return found.map { parent ->
			val own = children.getValue(parent.requireId())
			parent.toOwnParent(own, known = own.any { !it.hidesParentFrom(teacherId) }, withPhone = !isCenter)
		}.toResponse()
	}

	private fun textOf(search: String?) = search.orEmpty().trim().lowercase()

	private companion object {
		val SORTABLE = mapOf("name" to listOf("firstName", "lastName"), "createdAt" to listOf("createdAt"))
		val NEWEST_FIRST: Sort = Sort.by(Sort.Direction.DESC, "id")
	}
}
