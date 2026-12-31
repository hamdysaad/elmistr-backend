package com.elmistr.backend.config

import com.elmistr.backend.services.StorePurchaseService
import java.util.concurrent.TimeUnit
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/** Asks the stores about purchases for which a notification may have been lost. */
@Component
class StorePurchasesJob(private val purchases: StorePurchaseService) {
	private val log = LoggerFactory.getLogger(javaClass)

	@Scheduled(fixedDelay = 10, initialDelay = 2, timeUnit = TimeUnit.MINUTES)
	fun run() {
		// One by one, so that a problem with one does not keep the others.
		for (id in purchases.findToCheck()) {
			runCatching { purchases.check(id) }.onFailure { log.error("Could not check the store purchase {}", id, it) }
		}
	}
}
