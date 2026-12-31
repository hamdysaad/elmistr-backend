package com.elmistr.backend.config

import com.elmistr.backend.services.BookingService
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/** Every minute, gives back the seats that were not paid online in time. */
@Component
@EnableScheduling
class UnpaidBookingsJob(private val bookings: BookingService) {
	private val log = LoggerFactory.getLogger(javaClass)

	@Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
	fun run() {
		// One by one, so that a problem with one does not keep the others.
		for (id in bookings.findUnpaid()) {
			runCatching { bookings.closeUnpaid(id) }.onFailure { log.error("Could not close the unpaid booking {}", id, it) }
		}
	}
}
