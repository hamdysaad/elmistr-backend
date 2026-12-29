package com.elmistr.backend.entities

import com.elmistr.backend.enums.TeacherFileKind
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "teacher_files")
class TeacherFile(
	@Column(nullable = false)
	var userId: UUID,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var kind: TeacherFileKind,
	@Column(nullable = false)
	var storageKey: String,
	@Column(nullable = false)
	var contentType: String,
	@Column(nullable = false)
	var sizeBytes: Long,
	@Column(nullable = false)
	var uploadedAt: Instant,
) : AuditedEntity() {
	/** When an admin checked it. */
	var checkedAt: Instant? = null
}
