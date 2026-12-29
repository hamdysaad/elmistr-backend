package com.elmistr.backend.repositories

import com.elmistr.backend.entities.SocialAccount
import com.elmistr.backend.enums.SocialProvider
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface SocialAccountRepository : JpaRepository<SocialAccount, UUID> {
	fun findByProviderAndProviderUserId(provider: SocialProvider, providerUserId: String): SocialAccount?
	fun existsByUserIdAndProvider(userId: UUID, provider: SocialProvider): Boolean
}
