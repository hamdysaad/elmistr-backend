package com.elmistr.backend.config

import com.elmistr.backend.services.CodeProviderService
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.stereotype.Component

/** A provider that is new in the code appears in the dashboard by itself, switched off. */
@Component
class CodeProviderInitializer(private val providers: CodeProviderService) : ApplicationRunner {
	override fun run(args: ApplicationArguments) = providers.addMissing()
}
