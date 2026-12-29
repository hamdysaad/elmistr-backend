package com.elmistr.backend.config

import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.services.UserService
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

@ConfigurationProperties("app.super-admin")
data class SuperAdminProperties(val email: String = "", val password: String = "")

/** Creates the first super admin, since only a super admin can create another. */
@Component
class SuperAdminInitializer(
	private val properties: SuperAdminProperties,
	private val users: UserRepository,
	private val userService: UserService,
) : ApplicationRunner {
	private val log = LoggerFactory.getLogger(javaClass)

	override fun run(args: ApplicationArguments) {
		if (users.existsByRole(RoleName.SUPER_ADMIN)) return
		if (properties.email.isBlank() || properties.password.isBlank()) {
			log.warn("There is no super admin. Set SUPER_ADMIN_EMAIL and SUPER_ADMIN_PASSWORD to create one.")
			return
		}
		userService.createAccount(
			firstName = "Super",
			lastName = "Admin",
			email = properties.email,
			phone = null,
			password = properties.password,
			roleNames = setOf(RoleName.SUPER_ADMIN),
			status = UserStatus.ACTIVE,
		)
		log.info("Created the first super admin")
	}
}
