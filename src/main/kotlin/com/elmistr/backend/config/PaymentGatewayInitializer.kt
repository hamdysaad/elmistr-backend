package com.elmistr.backend.config

import com.elmistr.backend.services.PaymentGatewayService
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.stereotype.Component

/** A gateway that is new in the code appears in the dashboard by itself, switched off. */
@Component
class PaymentGatewayInitializer(private val gateways: PaymentGatewayService) : ApplicationRunner {
	override fun run(args: ApplicationArguments) = gateways.addMissing()
}
