package com.elmistr.backend.services

import com.elmistr.backend.entities.AuditedEntity
import com.elmistr.backend.entities.Center
import com.elmistr.backend.entities.Child
import com.elmistr.backend.entities.Grade
import com.elmistr.backend.entities.Role
import com.elmistr.backend.entities.Subject
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.AuditedKind
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.responses.AuditPerson
import com.elmistr.backend.responses.AuditResponse
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Who added something and who last changed it. [AuditedEntity] records it. */
@Service
class AuditService(private val entities: EntityManager) : BaseService() {

	@Transactional(readOnly = true)
	fun of(kind: AuditedKind, id: Long): AuditResponse {
		val (type, notFound) = when (kind) {
			AuditedKind.USER -> User::class to ErrorCode.USER_NOT_FOUND
			AuditedKind.CHILD -> Child::class to ErrorCode.CHILD_NOT_FOUND
			AuditedKind.CENTER -> Center::class to ErrorCode.CENTER_NOT_FOUND
			AuditedKind.GRADE -> Grade::class to ErrorCode.GRADE_NOT_FOUND
			AuditedKind.SUBJECT -> Subject::class to ErrorCode.SUBJECT_NOT_FOUND
			AuditedKind.ROLE -> Role::class to ErrorCode.ROLE_NOT_FOUND
		}
		val found: AuditedEntity = entities.find(type.java, id).orNotFound(notFound)
		return AuditResponse(found.createdAt, person(found.createdBy), found.updatedAt, person(found.updatedBy))
	}

	private fun person(id: Long?): AuditPerson? =
		id?.let { entities.find(User::class.java, it) }?.let { AuditPerson(it.requireId(), it.fullName) }
}
