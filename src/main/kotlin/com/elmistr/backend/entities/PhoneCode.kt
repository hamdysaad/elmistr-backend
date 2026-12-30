package com.elmistr.backend.entities

import com.elmistr.backend.enums.CodePurpose
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

@Entity
@Table(name = "phone_codes")
class PhoneCode(
	@Column(nullable = false)
	var phone: String,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var purpose: CodePurpose,
	@Column(nullable = false)
	var codeHash: String,
	@Column(nullable = false)
	var createdAt: Instant,
	@Column(nullable = false)
	var expiresAt: Instant,
) : BaseEntity() {
	@Column(nullable = false)
	var attempts: Int = 0

	var usedAt: Instant? = null

	/** It may have gone to an email address, so it proves nothing about the phone number. */
	@Column(nullable = false)
	var emailed: Boolean = false
}
