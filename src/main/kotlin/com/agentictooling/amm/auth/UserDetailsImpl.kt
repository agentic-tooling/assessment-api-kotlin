package com.agentictooling.amm.auth

import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.UserDetails
import java.util.UUID

/**
 * Bridge between UserEntity / JWT claims and Spring Security.
 * Stored as the principal inside the SecurityContext so that controllers
 * can retrieve userId, email, roles, and orgIds without extra DB lookups.
 */
data class UserDetailsImpl(
    val userId: UUID,
    val email: String,
    val roles: List<String>,
    val orgIds: List<UUID>
) : UserDetails {

    override fun getAuthorities(): Collection<GrantedAuthority> =
        roles.map { SimpleGrantedAuthority("ROLE_$it") }

    override fun getPassword(): String? = null // not needed after authentication

    override fun getUsername(): String = email

    override fun isAccountNonExpired(): Boolean = true

    override fun isAccountNonLocked(): Boolean = true

    override fun isCredentialsNonExpired(): Boolean = true

    override fun isEnabled(): Boolean = true
}
