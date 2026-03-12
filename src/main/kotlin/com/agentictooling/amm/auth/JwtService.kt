package com.agentictooling.amm.auth

import io.jsonwebtoken.Claims
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

@Service
class JwtService(
    @Value("\${app.jwt.secret}") private val secret: String,
    @Value("\${app.jwt.expiration}") private val accessTtlMs: Long,
    @Value("\${app.jwt.refresh-expiration}") private val refreshTtlMs: Long
) {

    private val signingKey: SecretKey by lazy {
        Keys.hmacShaKeyFor(secret.toByteArray())
    }

    fun generateAccessToken(user: UserEntity, orgIds: List<UUID>): String {
        val now = Date()
        val expiry = Date(now.time + accessTtlMs)

        return Jwts.builder()
            .subject(user.id.toString())
            .claim("email", user.email)
            .claim("roles", user.roles)
            .claim("orgIds", orgIds.map { it.toString() })
            .issuedAt(now)
            .expiration(expiry)
            .signWith(signingKey)
            .compact()
    }

    fun generateRefreshToken(user: UserEntity): String {
        val now = Date()
        val expiry = Date(now.time + refreshTtlMs)

        return Jwts.builder()
            .subject(user.id.toString())
            .issuedAt(now)
            .expiration(expiry)
            .signWith(signingKey)
            .compact()
    }

    /**
     * Validates the token and returns its claims.
     * Throws [JwtException] or [ExpiredJwtException] on failure.
     */
    fun validateToken(token: String): Claims {
        return Jwts.parser()
            .verifyWith(signingKey)
            .build()
            .parseSignedClaims(token)
            .payload
    }

    fun extractUserId(token: String): UUID {
        return UUID.fromString(validateToken(token).subject)
    }

    fun extractEmail(token: String): String {
        return validateToken(token).get("email", String::class.java)
    }

    @Suppress("UNCHECKED_CAST")
    fun extractRoles(token: String): List<String> {
        return validateToken(token).get("roles", List::class.java) as List<String>
    }

    @Suppress("UNCHECKED_CAST")
    fun extractOrgIds(token: String): List<UUID> {
        val raw = validateToken(token).get("orgIds", List::class.java) as? List<String> ?: emptyList()
        return raw.map { UUID.fromString(it) }
    }

    fun getAccessTtlMs(): Long = accessTtlMs
}
