package com.agentictooling.amm.progress

import com.ninjasquad.springmockk.MockkBean
import com.agentictooling.amm.auth.JwtService
import com.agentictooling.amm.auth.UserDetailsImpl
import com.agentictooling.amm.config.RateLimitConfig
import com.agentictooling.amm.config.SecurityConfig
import io.mockk.every
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import java.math.BigDecimal
import java.time.Instant
import java.util.*

@WebMvcTest(ProgressController::class)
@Import(SecurityConfig::class, RateLimitConfig::class)
class ProgressControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockkBean
    private lateinit var progressService: ProgressService

    @MockkBean
    private lateinit var jwtService: JwtService

    private val orgId = UUID.randomUUID()

    private fun userWithOrg(vararg orgIds: UUID) = UserDetailsImpl(
        userId = UUID.randomUUID(),
        email = "user@example.com",
        roles = listOf("USER"),
        orgIds = orgIds.toList()
    )

    private fun adminUser() = UserDetailsImpl(
        userId = UUID.randomUUID(),
        email = "admin@example.com",
        roles = listOf("ADMIN"),
        orgIds = emptyList()
    )

    @Nested
    inner class GetProgress {

        @Test
        fun `get progress for own org returns data`() {
            val entry = ProgressEntry(
                assessmentId = UUID.randomUUID(),
                completedAt = Instant.now(),
                dimensionName = "Tooling",
                dimensionSlug = "tooling",
                score = BigDecimal("3.50"),
                maturityLevel = "Level 4: Managed",
                previousScore = BigDecimal("2.50"),
                delta = BigDecimal("1.00")
            )

            every { progressService.getProgress(orgId, null) } returns listOf(entry)

            mockMvc.get("/api/v1/organizations/$orgId/progress") {
                with(user(userWithOrg(orgId)))
            }.andExpect {
                status { isOk() }
                jsonPath("$.length()") { value(1) }
                jsonPath("$[0].dimensionName") { value("Tooling") }
                jsonPath("$[0].score") { value(3.50) }
                jsonPath("$[0].delta") { value(1.00) }
            }
        }

        @Test
        fun `get progress with dimension filter`() {
            every { progressService.getProgress(orgId, "tooling") } returns emptyList()

            mockMvc.get("/api/v1/organizations/$orgId/progress") {
                with(user(userWithOrg(orgId)))
                param("dimension", "tooling")
            }.andExpect {
                status { isOk() }
                jsonPath("$.length()") { value(0) }
            }
        }

        @Test
        fun `user without org access gets 403`() {
            val otherOrgId = UUID.randomUUID()

            mockMvc.get("/api/v1/organizations/$orgId/progress") {
                with(user(userWithOrg(otherOrgId)))
            }.andExpect {
                status { isForbidden() }
            }
        }

        @Test
        fun `admin can access any org progress`() {
            every { progressService.getProgress(orgId, null) } returns emptyList()

            mockMvc.get("/api/v1/organizations/$orgId/progress") {
                with(user(adminUser()))
            }.andExpect {
                status { isOk() }
            }
        }
    }
}
