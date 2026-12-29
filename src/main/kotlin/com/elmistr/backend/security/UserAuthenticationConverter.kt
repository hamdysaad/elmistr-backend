package com.elmistr.backend.security

import com.elmistr.backend.repositories.CenterRepository
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.repositories.UserRepository
import org.springframework.core.convert.converter.Converter
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * Loads the user on every request instead of trusting roles written in the token,
 * so suspending someone, changing their roles or deactivating their center takes effect immediately.
 */
@Component
class UserAuthenticationConverter(private val users: UserRepository, private val centers: CenterRepository) : Converter<Jwt, AbstractAuthenticationToken> {

	@Transactional(readOnly = true)
	override fun convert(jwt: Jwt): AbstractAuthenticationToken {
		val user = users.findByIdOrNull(jwt.userId)
		if (user == null || user.status == UserStatus.SUSPENDED) throw InvalidBearerTokenException("Account is not active")
		if (user.managedCenterId?.let(centers::existsByIdAndActiveFalse) == true) throw InvalidBearerTokenException("Center is not active")
		val authorities = user.roleNames().map { SimpleGrantedAuthority("ROLE_$it") } +
			user.effectivePermissions().map { SimpleGrantedAuthority(it.name) }
		return JwtAuthenticationToken(jwt, authorities, user.requireId().toString())
	}
}
