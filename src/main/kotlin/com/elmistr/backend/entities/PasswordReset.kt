package com.elmistr.backend.entities

import jakarta.persistence.*
import java.time.Instant
import java.util.UUID

/** A code sent to [phone]. Once the code is entered, [tokenHash] is set and that token can set a new password. */
@Entity
@Table(name = "password_resets")
class PasswordReset(
	@Column(nullable = false)
	var userId: UUID,
	@Column(nullable = false)
	var phone: String,
	@Column(nullable = false)
	var codeHash: String,
	@Column(nullable = false)
	var createdAt: Instant,
	@Column(nullable = false)
	var expiresAt: Instant,
) : BaseEntity() {
	@Column(nullable = false)
	var attempts: Int = 0

	var tokenHash: String? = null
	var verifiedAt: Instant? = null
	var usedAt: Instant? = null
}
