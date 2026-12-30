package com.elmistr.backend.entities

import jakarta.persistence.*
import java.time.Instant
import java.util.UUID

/** A code sent to [phone] or [email]. Once the code is entered, [tokenHash] is set and that token can set a new password. */
@Entity
@Table(name = "password_resets")
class PasswordReset(
	@Column(nullable = false)
	var userId: UUID,
	var phone: String?,
	var email: String?,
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

	/** It may have gone to the email address, so it proves nothing about the phone number. */
	@Column(nullable = false)
	var emailed: Boolean = false
}
