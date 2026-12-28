package com.elmistr.backend.entities

import com.elmistr.backend.enums.SocialProvider
import jakarta.persistence.*
import java.time.Instant
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

@Entity
@Table(name = "social_accounts")
class SocialAccount(
	@Column(nullable = false)
	var userId: Long,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var provider: SocialProvider,
	@Column(nullable = false)
	var providerUserId: String,
) {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	var id: Long? = null

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	var createdAt: Instant? = null
}
