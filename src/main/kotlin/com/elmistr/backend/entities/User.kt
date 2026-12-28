package com.elmistr.backend.entities

import com.elmistr.backend.enums.Permission
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.UserStatus
import jakarta.persistence.*
import java.time.Instant
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.UpdateTimestamp
import org.hibernate.type.SqlTypes

@Entity
@Table(name = "users")
class User(
	@Column(nullable = false)
	var fullName: String,
	var email: String? = null,
	var phone: String? = null,
	/** Null for people who have only signed in through a social provider. */
	var passwordHash: String? = null,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var status: UserStatus = UserStatus.ACTIVE,
) {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	var id: Long? = null

	@Column(nullable = false)
	var emailVerified: Boolean = false

	@Column(nullable = false)
	var phoneVerified: Boolean = false

	@ManyToMany
	@JoinTable(
		name = "user_roles",
		joinColumns = [JoinColumn(name = "user_id")],
		inverseJoinColumns = [JoinColumn(name = "role_id")],
	)
	var roles: MutableSet<Role> = mutableSetOf()

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	var createdAt: Instant? = null

	@UpdateTimestamp
	@Column(nullable = false)
	var updatedAt: Instant? = null

	fun requireId(): Long = checkNotNull(id) { "User has not been saved" }

	fun roleNames(): Set<RoleName> = roles.mapTo(sortedSetOf()) { it.name }

	fun effectivePermissions(): Set<Permission> = roles.flatMapTo(sortedSetOf()) { it.effectivePermissions() }

	fun isPrivileged(): Boolean = roles.any { it.name.isPrivileged }
}
