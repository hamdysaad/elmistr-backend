package com.elmistr.backend.config

import com.elmistr.backend.services.StoreAccountService
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.stereotype.Component

@Component
class StoreAccountInitializer(private val stores: StoreAccountService) : ApplicationRunner {
	override fun run(args: ApplicationArguments) = stores.addMissing()
}
