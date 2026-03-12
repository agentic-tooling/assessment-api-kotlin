package com.agentictooling.amm.auth

import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.*

class JwtServiceTest {

    private val secret = "testSecretKeyThatIsAtLeast256BitsLongForHmacSha256Algorithm!!"
    private val accessTtlMs = 3600000L  // 1 hour
    private val refreshTtlMs = 604800000L  // 7 days

    private lateinit var jwtService: JwtService

    private val testUser = UserEntity(
        id = UUID.randomUUID(),
        email = "test@example.com",
        passwordHash = "hashed",
        roles = listOf("USER", "ADMIN")
    )

    private val testOrgIds = listOf(UUID.randomUUID(), UUID.randomUUID())

    @BeforeEach
    fun setUp() {
        jwtService = JwtService(secret, accessTtlMs, refreshTtlMs)
    }

    @Nested
    inner class GenerateAccessToken {

        @Test
        fun `access token contains correct subject`() {
            val token = jwtService.generateAccessToken(testUser, testOrgIds)
            val claims = jwtService.validateToken(token)

            assertEquals(testUser.id.toString(), claims.subject)
        }

        @Test
        fun `access token contains email claim`() {
            val token = jwtService.generateAccessToken(testUser, testOrgIds)
            val email = jwtService.extractEmail(token)

            assertEquals("test@example.com", email)
        }

        @Test
        fun `access token contains roles claim`() {
            val token = jwtService.generateAccessToken(testUser, testOrgIds)
            val roles = jwtService.extractRoles(token)

            assertEquals(listOf("USER", "ADMIN"), roles)
        }

        @Test
        fun `access token contains orgIds claim`() {
            val token = jwtService.generateAccessToken(testUser, testOrgIds)
            val orgIds = jwtService.extractOrgIds(token)

            assertEquals(testOrgIds, orgIds)
        }

        @Test
        fun `access token has issuedAt and expiration`() {
            val beforeGeneration = Date()
            val token = jwtService.generateAccessToken(testUser, testOrgIds)
            val claims = jwtService.validateToken(token)

            assertNotNull(claims.issuedAt)
            assertNotNull(claims.expiration)
            assertTrue(claims.expiration.after(claims.issuedAt))
            // Expiration should be approximately accessTtlMs in the future
            val expectedExpiry = claims.issuedAt.time + accessTtlMs
            assertTrue(Math.abs(claims.expiration.time - expectedExpiry) < 1000)
        }
    }

    @Nested
    inner class GenerateRefreshToken {

        @Test
        fun `refresh token contains subject`() {
            val token = jwtService.generateRefreshToken(testUser)
            val claims = jwtService.validateToken(token)

            assertEquals(testUser.id.toString(), claims.subject)
        }

        @Test
        fun `refresh token does not contain email or roles`() {
            val token = jwtService.generateRefreshToken(testUser)
            val claims = jwtService.validateToken(token)

            assertNull(claims.get("email", String::class.java))
            assertNull(claims.get("roles", List::class.java))
        }

        @Test
        fun `refresh token has longer expiration than access token`() {
            val accessToken = jwtService.generateAccessToken(testUser, testOrgIds)
            val refreshToken = jwtService.generateRefreshToken(testUser)

            val accessClaims = jwtService.validateToken(accessToken)
            val refreshClaims = jwtService.validateToken(refreshToken)

            assertTrue(refreshClaims.expiration.after(accessClaims.expiration))
        }
    }

    @Nested
    inner class ValidateToken {

        @Test
        fun `valid token is validated successfully`() {
            val token = jwtService.generateAccessToken(testUser, testOrgIds)
            val claims = jwtService.validateToken(token)

            assertNotNull(claims)
            assertEquals(testUser.id.toString(), claims.subject)
        }

        @Test
        fun `expired token throws ExpiredJwtException`() {
            // Create a service with 0ms TTL (instant expiry)
            val expiredService = JwtService(secret, 0L, 0L)
            val token = expiredService.generateAccessToken(testUser, testOrgIds)

            // The token is generated with now() + 0ms = already expired (or about to be)
            // We need a small delay or use negative; since 0 means now, let's wait a tiny bit
            Thread.sleep(10)

            assertThrows<ExpiredJwtException> {
                jwtService.validateToken(token)
            }
        }

        @Test
        fun `tampered token throws JwtException`() {
            val token = jwtService.generateAccessToken(testUser, testOrgIds)
            val tamperedToken = token.dropLast(5) + "XXXXX"

            assertThrows<JwtException> {
                jwtService.validateToken(tamperedToken)
            }
        }

        @Test
        fun `token signed with different key throws JwtException`() {
            val differentKeyService = JwtService(
                "aCompletelyDifferentSecretKeyThatIsAlso256BitsLong!!!",
                accessTtlMs,
                refreshTtlMs
            )
            val token = differentKeyService.generateAccessToken(testUser, testOrgIds)

            assertThrows<JwtException> {
                jwtService.validateToken(token)
            }
        }
    }

    @Nested
    inner class ExtractUserId {

        @Test
        fun `extractUserId returns correct UUID`() {
            val token = jwtService.generateAccessToken(testUser, testOrgIds)
            val userId = jwtService.extractUserId(token)

            assertEquals(testUser.id, userId)
        }
    }

    @Test
    fun `getAccessTtlMs returns configured value`() {
        assertEquals(accessTtlMs, jwtService.getAccessTtlMs())
    }
}
