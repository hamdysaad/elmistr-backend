package com.elmistr.backend.repositories

import com.elmistr.backend.entities.SocialAccount
import com.elmistr.backend.enums.SocialProvider
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface SocialAccountRepository : JpaRepository<SocialAccount, UUID> {
	/** At most two: one of a teacher and one of a user. */
	fun findByProviderAndProviderUserId(provider: SocialProvider, providerUserId: String): List<SocialAccount>
	fun existsByUserIdAndProvider(userId: UUID, provider: SocialProvider): Boolean
}
