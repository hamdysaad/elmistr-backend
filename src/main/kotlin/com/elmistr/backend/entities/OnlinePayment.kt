package com.elmistr.backend.entities

import com.elmistr.backend.enums.OnlinePaymentStatus
import com.elmistr.backend.enums.PaymentGatewayType
import com.elmistr.backend.enums.PaymentMethod
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

/** One time that a parent went to the page of a payment company for a [payment]. Only a signed message of that company makes it paid. */
@Entity
@Table(name = "online_payments")
class OnlinePayment(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "payment_id", nullable = false, updatable = false)
	var payment: Payment,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false, updatable = false)
	var way: PaymentMethod,
	/** To whom the payment company sends the money. */
	@Column(nullable = false, updatable = false)
	var merchantId: String,
	@Column(nullable = false, updatable = false)
	var expiresAt: Instant,
) : AuditedEntity() {
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "teacher_id", nullable = false, updatable = false)
	var teacher: User = payment.teacher

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	var user: User = payment.user

	@Column(updatable = false)
	var childId: UUID? = payment.childId

	@Column(nullable = false, updatable = false)
	var studentName: String = payment.studentName

	/** As the payment was then. It can change until the money arrives. The same goes for the two below. */
	@Column(nullable = false, updatable = false)
	var sessions: Int = payment.sessions

	@Column(nullable = false, updatable = false)
	var missed: Int = payment.missed

	@Column(nullable = false, updatable = false)
	var amount: Int = payment.amount

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var status: OnlinePaymentStatus = OnlinePaymentStatus.PENDING

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	var gateway: PaymentGatewayType? = null

	/** The number of the [gateway] for it. */
	var orderId: String? = null
	var checkoutUrl: String? = null
	var transactionId: String? = null
	var cardEnding: String? = null
	var paidAt: Instant? = null

	/** The money arrived, but could not be used. An admin gives it back at the payment company. */
	@Column(nullable = false)
	var needsReview: Boolean = false

	fun statusAt(moment: Instant) = if (status == OnlinePaymentStatus.PENDING && expiresAt <= moment) OnlinePaymentStatus.EXPIRED else status
}
