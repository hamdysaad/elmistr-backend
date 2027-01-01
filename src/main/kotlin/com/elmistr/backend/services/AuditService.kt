package com.elmistr.backend.services

import com.elmistr.backend.entities.AppSetting
import com.elmistr.backend.entities.AppVersion
import com.elmistr.backend.entities.AuditedEntity
import com.elmistr.backend.entities.Center
import com.elmistr.backend.entities.Child
import com.elmistr.backend.entities.Grade
import com.elmistr.backend.entities.Role
import com.elmistr.backend.entities.Subject
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.AuditAction
import com.elmistr.backend.enums.AuditedKind
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.getIdOrNull
import com.elmistr.backend.responses.AuditChange
import com.elmistr.backend.responses.AuditLogEntry
import com.elmistr.backend.responses.AuditPerson
import com.elmistr.backend.responses.AuditResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.toResponse
import jakarta.persistence.EntityManager
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Sort
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper
import java.util.UUID

/** Who added something and who last changed it, which [AuditedEntity] records, and the log, which [AuditRecorder] writes. */
@Service
class AuditService(
	private val entities: EntityManager,
	private val jdbc: JdbcClient,
	private val json: JsonMapper,
) : BaseService() {

	@Transactional(readOnly = true)
	fun of(kind: AuditedKind, id: UUID): AuditResponse {
		val found = find(kind, id)
		return AuditResponse(found.createdAt, person(found.createdBy), found.updatedAt, person(found.updatedBy))
	}

	/** Newest first. The log of something deleted can still be read. */
	@Transactional(readOnly = true)
	fun log(kind: AuditedKind, id: UUID, page: Int, size: Int): PageResponse<AuditLogEntry> {
		val pageable = pageOf(page, size, null, emptyMap(), Sort.unsorted())
		val total = jdbc.sql("select count(*) from audit_log where kind = ? and record_id = ?").params(kind.name, id.toString()).query(Long::class.java).single()
		if (total == 0L) find(kind, id)
		val entries = jdbc.sql(
			"""
			select l.id, l.action, l.happened_at, l.changes, l.actor_id, trim(concat(u.first_name, ' ', u.last_name)) as actor
			from audit_log l left join users u on u.id = l.actor_id
			where l.kind = :kind and l.record_id = :id order by l.id desc limit :size offset :offset
			""",
		).param("kind", kind.name).param("id", id.toString()).param("size", size).param("offset", pageable.offset).query { row, _ ->
			AuditLogEntry(
				row.getLong("id"),
				AuditAction.valueOf(row.getString("action")),
				row.getObject("happened_at", LocalDateTime::class.java).toInstant(ZoneOffset.UTC),
				row.getIdOrNull("actor_id")?.let { AuditPerson(it, row.getString("actor").orEmpty()) },
				json.readValue(row.getString("changes"), Array<AuditChange>::class.java).toList(),
			)
		}.list()
		return PageImpl(entries, pageable, total).toResponse()
	}

	private fun find(kind: AuditedKind, id: UUID): AuditedEntity {
		val (type, notFound) = when (kind) {
			AuditedKind.USER -> User::class to ErrorCode.USER_NOT_FOUND
			AuditedKind.CHILD -> Child::class to ErrorCode.CHILD_NOT_FOUND
			AuditedKind.CENTER -> Center::class to ErrorCode.CENTER_NOT_FOUND
			AuditedKind.GRADE -> Grade::class to ErrorCode.GRADE_NOT_FOUND
			AuditedKind.SUBJECT -> Subject::class to ErrorCode.SUBJECT_NOT_FOUND
			AuditedKind.ROLE -> Role::class to ErrorCode.ROLE_NOT_FOUND
			AuditedKind.APP_VERSION -> AppVersion::class to ErrorCode.APP_VERSION_NOT_FOUND
			AuditedKind.APP_SETTING -> AppSetting::class to ErrorCode.APP_SETTING_NOT_FOUND
		}
		return entities.find(type.java, id).orNotFound(notFound)
	}

	private fun person(id: UUID?): AuditPerson? =
		id?.let { entities.find(User::class.java, it) }?.let { AuditPerson(it.requireId(), it.fullName) }
}
