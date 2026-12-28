package com.elmistr.backend.repositories

import com.elmistr.backend.entities.SocialAccount
import com.elmistr.backend.enums.SocialProvider
import org.springframework.data.jpa.repository.JpaRepository

interface SocialAccountRepository : JpaRepository<SocialAccount, Long> {
	fun findByProviderAndProviderUserId(provider: SocialProvider, providerUserId: String): SocialAccount?
	fun existsByUserIdAndProvider(userId: Long, provider: SocialProvider): Boolean
}
