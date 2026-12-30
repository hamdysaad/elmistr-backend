package com.elmistr.backend.entities

import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.enums.OtpProvider
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

/** Our account at a company that sends one-time codes, for every channel it can send by. */
@Entity
@Table(name = "code_providers")
class CodeProvider(
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var type: OtpProvider,
	/** JSON, without the secrets. */
	@Column(nullable = false)
	var settings: String,
	/** Encrypted JSON, see `ProviderSettings`. */
	@Column(nullable = false)
	var secrets: String,
) : AuditedEntity() {
	@Column(nullable = false)
	var active: Boolean = false

	/** Its place in the order in which providers are tried. */
	@Column(nullable = false)
	var sortOrder: Int = 0

	var lastSentAt: Instant? = null
	var lastFailedAt: Instant? = null
	/** What went wrong at [lastFailedAt]. */
	var lastError: String? = null
}

/** Whether a channel is used, and its place in the order in which they are tried. */
@Entity
@Table(name = "code_channels")
class CodeChannelOrder(
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var channel: OtpChannel,
	@Column(nullable = false)
	var sortOrder: Int,
) : BaseEntity() {
	@Column(nullable = false)
	var active: Boolean = true
}
