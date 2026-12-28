package com.elmistr.backend.entities

import com.elmistr.backend.enums.Permission
import com.elmistr.backend.enums.RoleName
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

@Entity
@Table(name = "roles")
class Role(
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var name: RoleName,
) {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	var id: Long? = null

	@ElementCollection
	@CollectionTable(name = "role_permissions", joinColumns = [JoinColumn(name = "role_id")])
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(name = "permission", nullable = false)
	var permissions: MutableSet<Permission> = mutableSetOf()

	fun effectivePermissions(): Set<Permission> =
		if (name == RoleName.SUPER_ADMIN) Permission.entries.toSet() else permissions.toSet()
}
