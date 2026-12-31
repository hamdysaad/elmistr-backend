package com.elmistr.backend.entities

import com.elmistr.backend.enums.OtpProvider
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

/** Our account at a company that sends one-time codes. */
@Entity
@Table(name = "code_providers")
class CodeProvider(
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var type: OtpProvider,
	@Column(nullable = false)
	override var settings: String,
	@Column(nullable = false)
	override var secrets: String,
) : AuditedEntity(), ProviderAccount {
	override val fields get() = type.fields

	@Column(nullable = false)
	var active: Boolean = false

	/** Its place in the order in which the providers of its channel are tried. */
	@Column(nullable = false)
	var sortOrder: Int = 0

	var lastSentAt: Instant? = null
	var lastFailedAt: Instant? = null
	/** What went wrong at [lastFailedAt]. */
	var lastError: String? = null
}
