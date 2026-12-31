package com.elmistr.backend.entities

import com.elmistr.backend.enums.PayoutKind
import com.elmistr.backend.enums.PayoutStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import java.time.Instant
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

/** Where the payment company sends what parents pay a teacher online. We never hold that money. */
@Entity
@Table(name = "payout_accounts")
class PayoutAccount(
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "teacher_id", nullable = false, updatable = false)
	var teacher: User,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var kind: PayoutKind,
	@Column(nullable = false)
	var holderName: String,
	/** Encrypted. */
	@Column(nullable = false)
	var number: String,
	/** The last digits, which can be shown. */
	@Column(nullable = false)
	var ending: String,
	@Column(nullable = false)
	var sentAt: Instant,
) : AuditedEntity() {
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var status: PayoutStatus = PayoutStatus.CHECKING

	var rejectReason: String? = null

	/** The number that the payment company gave to the teacher. */
	var merchantId: String? = null
	var checkedAt: Instant? = null

	/** What the teacher chose. See [cash] and [online] for what really works. */
	@Column(nullable = false)
	var acceptsCash: Boolean = true

	@Column(nullable = false)
	var acceptsOnline: Boolean = true

	val online: Boolean get() = acceptsOnline && status == PayoutStatus.CHECKED && merchantId != null

	/** One way always works. */
	val cash: Boolean get() = acceptsCash || !online
}
