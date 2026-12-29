package com.elmistr.backend.entities

import com.elmistr.backend.enums.SocialProvider
import jakarta.persistence.*
import java.time.Instant
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.util.UUID

@Entity
@Table(name = "social_accounts")
class SocialAccount(
	@Column(nullable = false)
	var userId: UUID,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var provider: SocialProvider,
	@Column(nullable = false)
	var providerUserId: String,
) : BaseEntity() {
	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	var createdAt: Instant? = null
}
