package com.elmistr.backend.entities

import com.elmistr.backend.enums.PaymentGatewayType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

/** Our account at a company that takes payments. */
@Entity
@Table(name = "payment_gateways")
class PaymentGateway(
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var type: PaymentGatewayType,
	@Column(nullable = false)
	override var settings: String,
	@Column(nullable = false)
	override var secrets: String,
	/** Its place in the order in which they are tried. */
	@Column(nullable = false)
	var sortOrder: Int,
) : AuditedEntity(), ProviderAccount {
	override val fields get() = type.fields

	@Column(nullable = false)
	var active: Boolean = false

	/** When it last made a payment to be paid. */
	var lastUsedAt: Instant? = null
	var lastFailedAt: Instant? = null
	/** What went wrong at [lastFailedAt]. */
	var lastError: String? = null
}
