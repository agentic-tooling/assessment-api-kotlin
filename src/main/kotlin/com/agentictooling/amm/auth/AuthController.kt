package com.agentictooling.amm.auth

import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

// ── Request / Response DTOs ─────────────────────────────────────────

data class RegisterRequest(
    @field:NotBlank(message = "Email is required")
    @field:Email(message = "Must be a valid email address")
    val email: String,

    @field:NotBlank(message = "Password is required")
    @field:Size(min = 8, message = "Password must be at least 8 characters")
    val password: String,

    val name: String? = null
)

data class LoginRequest(
    @field:NotBlank(message = "Email is required")
    @field:Email(message = "Must be a valid email address")
    val email: String,

    @field:NotBlank(message = "Password is required")
    val password: String
)

data class RefreshRequest(
    @field:NotBlank(message = "Refresh token is required")
    val refreshToken: String
)

data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long
)

// ── Controller ──────────────────────────────────────────────────────

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val userRepository: UserRepository,
    private val jwtService: JwtService,
    private val passwordEncoder: PasswordEncoder,
    private val jdbcTemplate: JdbcTemplate
) {

    @PostMapping("/register")
    fun register(@Valid @RequestBody request: RegisterRequest): ResponseEntity<AuthResponse> {
        val existing = userRepository.findByEmail(request.email)
        if (existing != null) {
            throw IllegalArgumentException("Email already in use")
        }

        val user = userRepository.save(
            UserEntity(
                email = request.email,
                passwordHash = passwordEncoder.encode(request.password)
            )
        )

        val orgIds = findOrgIdsForUser(requireNotNull(user.id) { "User ID must not be null" })

        val response = AuthResponse(
            accessToken = jwtService.generateAccessToken(user, orgIds),
            refreshToken = jwtService.generateRefreshToken(user),
            expiresIn = jwtService.getAccessTtlMs() / 1000
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): ResponseEntity<AuthResponse> {
        val user = userRepository.findByEmail(request.email)
            ?: throw IllegalArgumentException("Invalid email or password")

        if (!passwordEncoder.matches(request.password, user.passwordHash)) {
            throw IllegalArgumentException("Invalid email or password")
        }

        val orgIds = findOrgIdsForUser(requireNotNull(user.id) { "User ID must not be null" })

        val response = AuthResponse(
            accessToken = jwtService.generateAccessToken(user, orgIds),
            refreshToken = jwtService.generateRefreshToken(user),
            expiresIn = jwtService.getAccessTtlMs() / 1000
        )
        return ResponseEntity.ok(response)
    }

    @PostMapping("/refresh")
    fun refresh(@Valid @RequestBody request: RefreshRequest): ResponseEntity<AuthResponse> {
        val claims = try {
            jwtService.validateToken(request.refreshToken)
        } catch (ex: Exception) {
            throw IllegalArgumentException("Invalid or expired refresh token")
        }

        val userId = UUID.fromString(claims.subject)
        val user = userRepository.findById(userId)
            .orElseThrow { NoSuchElementException("User not found") }

        val orgIds = findOrgIdsForUser(requireNotNull(user.id) { "User ID must not be null" })

        val response = AuthResponse(
            accessToken = jwtService.generateAccessToken(user, orgIds),
            refreshToken = jwtService.generateRefreshToken(user),
            expiresIn = jwtService.getAccessTtlMs() / 1000
        )
        return ResponseEntity.ok(response)
    }

    // ── Helpers ─────────────────────────────────────────────────────

    private fun findOrgIdsForUser(userId: UUID): List<UUID> {
        return jdbcTemplate.queryForList(
            "SELECT organization_id FROM user_organizations WHERE user_id = ?",
            UUID::class.java,
            userId
        )
    }
}
