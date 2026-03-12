package com.agentictooling.amm.auth

import com.fasterxml.jackson.databind.ObjectMapper
import com.ninjasquad.springmockk.MockkBean
import com.agentictooling.amm.config.RateLimitConfig
import com.agentictooling.amm.config.SecurityConfig
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import java.util.*

@WebMvcTest(AuthController::class)
@Import(SecurityConfig::class, RateLimitConfig::class)
class AuthControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @MockkBean
    private lateinit var userRepository: UserRepository

    @MockkBean
    private lateinit var jwtService: JwtService

    @MockkBean
    private lateinit var passwordEncoder: PasswordEncoder

    @MockkBean
    private lateinit var jdbcTemplate: JdbcTemplate

    private val testUserId = UUID.randomUUID()

    private fun createTestUser(): UserEntity = UserEntity(
        id = testUserId,
        email = "test@example.com",
        passwordHash = "encoded-password",
        roles = listOf("USER")
    )

    @Nested
    inner class Register {

        @Test
        fun `register with valid data returns 201`() {
            val request = RegisterRequest(
                email = "new@example.com",
                password = "password123"
            )

            every { userRepository.findByEmail("new@example.com") } returns null
            every { passwordEncoder.encode("password123") } returns "encoded-hash"
            every { userRepository.save(any()) } returns UserEntity(
                id = testUserId,
                email = "new@example.com",
                passwordHash = "encoded-hash"
            )
            every { jdbcTemplate.queryForList(any<String>(), eq(UUID::class.java), any()) } returns emptyList()
            every { jwtService.generateAccessToken(any(), any()) } returns "access-token"
            every { jwtService.generateRefreshToken(any()) } returns "refresh-token"
            every { jwtService.getAccessTtlMs() } returns 3600000L

            mockMvc.post("/api/v1/auth/register") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isCreated() }
                jsonPath("$.accessToken") { value("access-token") }
                jsonPath("$.refreshToken") { value("refresh-token") }
                jsonPath("$.expiresIn") { value(3600) }
            }
        }

        @Test
        fun `register with duplicate email returns 400`() {
            val request = RegisterRequest(
                email = "existing@example.com",
                password = "password123"
            )

            every { userRepository.findByEmail("existing@example.com") } returns createTestUser()

            mockMvc.post("/api/v1/auth/register") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.message") { value("Email already in use") }
            }
        }

        @Test
        fun `register with invalid email returns 400`() {
            val request = mapOf(
                "email" to "not-an-email",
                "password" to "password123"
            )

            mockMvc.post("/api/v1/auth/register") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isBadRequest() }
            }
        }

        @Test
        fun `register with short password returns 400`() {
            val request = mapOf(
                "email" to "test@example.com",
                "password" to "short"
            )

            mockMvc.post("/api/v1/auth/register") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isBadRequest() }
            }
        }
    }

    @Nested
    inner class Login {

        @Test
        fun `login with valid credentials returns 200`() {
            val request = LoginRequest(
                email = "test@example.com",
                password = "password123"
            )
            val user = createTestUser()

            every { userRepository.findByEmail("test@example.com") } returns user
            every { passwordEncoder.matches("password123", user.passwordHash) } returns true
            every { jdbcTemplate.queryForList(any<String>(), eq(UUID::class.java), any()) } returns emptyList()
            every { jwtService.generateAccessToken(any(), any()) } returns "access-token"
            every { jwtService.generateRefreshToken(any()) } returns "refresh-token"
            every { jwtService.getAccessTtlMs() } returns 3600000L

            mockMvc.post("/api/v1/auth/login") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isOk() }
                jsonPath("$.accessToken") { value("access-token") }
                jsonPath("$.refreshToken") { value("refresh-token") }
            }
        }

        @Test
        fun `login with wrong password returns 400`() {
            val request = LoginRequest(
                email = "test@example.com",
                password = "wrong-password"
            )
            val user = createTestUser()

            every { userRepository.findByEmail("test@example.com") } returns user
            every { passwordEncoder.matches("wrong-password", user.passwordHash) } returns false

            mockMvc.post("/api/v1/auth/login") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.message") { value("Invalid email or password") }
            }
        }

        @Test
        fun `login with non-existent email returns 400`() {
            val request = LoginRequest(
                email = "nonexistent@example.com",
                password = "password123"
            )

            every { userRepository.findByEmail("nonexistent@example.com") } returns null

            mockMvc.post("/api/v1/auth/login") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.message") { value("Invalid email or password") }
            }
        }
    }

    @Nested
    inner class Refresh {

        @Test
        fun `refresh with valid token returns 200`() {
            val request = RefreshRequest(refreshToken = "valid-refresh-token")
            val user = createTestUser()

            val mockClaims = mockk<io.jsonwebtoken.Claims>()
            every { mockClaims.subject } returns testUserId.toString()

            every { jwtService.validateToken("valid-refresh-token") } returns mockClaims
            every { userRepository.findById(testUserId) } returns Optional.of(user)
            every { jdbcTemplate.queryForList(any<String>(), eq(UUID::class.java), any()) } returns emptyList()
            every { jwtService.generateAccessToken(any(), any()) } returns "new-access-token"
            every { jwtService.generateRefreshToken(any()) } returns "new-refresh-token"
            every { jwtService.getAccessTtlMs() } returns 3600000L

            mockMvc.post("/api/v1/auth/refresh") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isOk() }
                jsonPath("$.accessToken") { value("new-access-token") }
                jsonPath("$.refreshToken") { value("new-refresh-token") }
            }
        }

        @Test
        fun `refresh with invalid token returns 400`() {
            val request = RefreshRequest(refreshToken = "invalid-token")

            every { jwtService.validateToken("invalid-token") } throws RuntimeException("Invalid token")

            mockMvc.post("/api/v1/auth/refresh") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.message") { value("Invalid or expired refresh token") }
            }
        }

        @Test
        fun `refresh with blank token returns 400`() {
            val request = mapOf("refreshToken" to "")

            mockMvc.post("/api/v1/auth/refresh") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isBadRequest() }
            }
        }
    }
}
