package com.elmistr.backend.entities

import jakarta.persistence.*
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "refresh_tokens")
class RefreshToken(
	@Column(nullable = false)
	var userId: UUID,
	@Column(nullable = false)
	var tokenHash: String,
	@Column(nullable = false)
	var createdAt: Instant,
	@Column(nullable = false)
	var expiresAt: Instant,
	/** Stays the same while the tokens of one signed-in device are replaced. */
	@Column(nullable = false)
	var sessionId: String,
	@Embedded
	var device: Device?,
	var signedInAt: Instant?,
	var revokedAt: Instant? = null,
) : BaseEntity()
