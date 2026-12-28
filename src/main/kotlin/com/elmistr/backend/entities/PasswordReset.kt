package com.elmistr.backend.entities

import jakarta.persistence.*
import java.time.Instant

/** A code sent to [phone]. Once the code is entered, [tokenHash] is set and that token can set a new password. */
@Entity
@Table(name = "password_resets")
class PasswordReset(
	@Column(nullable = false)
	var userId: Long,
	@Column(nullable = false)
	var phone: String,
	@Column(nullable = false)
	var codeHash: String,
	@Column(nullable = false)
	var createdAt: Instant,
	@Column(nullable = false)
	var expiresAt: Instant,
) {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	var id: Long? = null

	@Column(nullable = false)
	var attempts: Int = 0

	var tokenHash: String? = null
	var verifiedAt: Instant? = null
	var usedAt: Instant? = null
}
