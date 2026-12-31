package com.elmistr.backend.entities

import com.elmistr.backend.enums.OtpChannel
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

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
