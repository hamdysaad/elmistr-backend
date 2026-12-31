package com.elmistr.backend.entities

import com.elmistr.backend.enums.StoreType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import java.time.Instant
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

/** Our account at a store in which teachers buy plans. */
@Entity
@Table(name = "store_accounts")
class StoreAccount(
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var type: StoreType,
	@Column(nullable = false)
	override var settings: String = "{}",
	@Column(nullable = false)
	override var secrets: String = "",
) : AuditedEntity(), ProviderAccount {
	override val fields get() = type.fields

	@Column(nullable = false)
	var active: Boolean = false

	/** Whether purchases without real money count. The people who review the app at Apple make them too. */
	@Column(nullable = false)
	var allowsTests: Boolean = false

	/** When it last answered. */
	var lastUsedAt: Instant? = null
	var lastFailedAt: Instant? = null
	/** What went wrong at [lastFailedAt]. */
	var lastError: String? = null
}
