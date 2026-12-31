package com.elmistr.backend.services.payments

import com.elmistr.backend.enums.PaymentGatewayType
import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("app.payments")
data class PaymentProperties(
	/** The address of this server on the internet, such as `https://example.com`. Without it nobody can pay. */
	val publicUrl: String = "",
) {
	init {
		require(publicUrl.isEmpty() || publicUrl.startsWith("https://")) { "PUBLIC_URL must start with https://" }
	}

	val canReceive: Boolean get() = publicUrl.isNotEmpty()
	val returnUrl: String get() = "${publicUrl.trimEnd('/')}/payment-done"
	fun callbackUrl(gateway: PaymentGatewayType) = "${publicUrl.trimEnd('/')}/api/payments/callbacks/$gateway"
}
