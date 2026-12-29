package com.elmistr.backend.entities

import com.elmistr.backend.enums.CenterMediaKind
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

/** An image or video of a center. */
@Entity
@Table(name = "center_media")
class CenterMedia(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "center_id")
	var center: Center,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var kind: CenterMediaKind,
	@Column(nullable = false)
	var storageKey: String,
	@Column(nullable = false)
	var contentType: String,
	@Column(nullable = false)
	var sizeBytes: Long,
	@Column(nullable = false)
	var uploadedAt: Instant,
) : AuditedEntity()
