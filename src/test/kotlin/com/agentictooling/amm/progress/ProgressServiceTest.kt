package com.agentictooling.amm.progress

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import com.agentictooling.amm.scoring.ScoringService
import java.math.BigDecimal
import java.util.UUID

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class ProgressServiceTest {

    companion object {
        @Container
        @JvmStatic
        val postgres = PostgreSQLContainer("postgres:16-alpine").apply {
            withDatabaseName("amm_test")
            withUsername("amm")
            withPassword("amm")
        }

        @DynamicPropertySource
        @JvmStatic
        fun configureProperties(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { postgres.jdbcUrl }
            registry.add("spring.datasource.username") { postgres.username }
            registry.add("spring.datasource.password") { postgres.password }
        }
    }

    @Autowired
    private lateinit var progressService: ProgressService

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    private val orgId = UUID.randomUUID()
    private val dimensionId = UUID.randomUUID()
    private val questionId = UUID.randomUUID()
    private val assessment1Id = UUID.randomUUID()
    private val assessment2Id = UUID.randomUUID()
    private val assessment3Id = UUID.randomUUID()

    @BeforeEach
    fun setUp() {
        // Clean up in reverse dependency order
        jdbcTemplate.update("DELETE FROM scores")
        jdbcTemplate.update("DELETE FROM responses")
        jdbcTemplate.update("DELETE FROM assessments")
        jdbcTemplate.update("DELETE FROM questions WHERE id = ?", questionId)
        jdbcTemplate.update("DELETE FROM dimensions WHERE id = ?", dimensionId)
        jdbcTemplate.update("DELETE FROM organizations WHERE id = ?", orgId)

        // Insert organization
        jdbcTemplate.update(
            "INSERT INTO organizations (id, name, slug) VALUES (?, ?, ?)",
            orgId, "Test Org", "test-org-${orgId.toString().take(8)}"
        )

        // Insert dimension
        jdbcTemplate.update(
            "INSERT INTO dimensions (id, name, slug, sort_order) VALUES (?, ?, ?, ?)",
            dimensionId, "Tooling", "tooling", 1
        )

        // Insert question
        jdbcTemplate.update(
            """INSERT INTO questions (id, dimension_id, text, weight, choices, sort_order, active)
               VALUES (?, ?, 'Test question', 1.00, '[]'::jsonb, 1, true)""",
            questionId, dimensionId
        )

        // Insert three completed assessments with increasing scores
        insertCompletedAssessment(assessment1Id, "2025-01-01T00:00:00Z", BigDecimal("1.50"))
        insertCompletedAssessment(assessment2Id, "2025-02-01T00:00:00Z", BigDecimal("2.75"))
        insertCompletedAssessment(assessment3Id, "2025-03-01T00:00:00Z", BigDecimal("3.50"))
    }

    private fun insertCompletedAssessment(assessmentId: UUID, completedAt: String, score: BigDecimal) {
        jdbcTemplate.update(
            """INSERT INTO assessments (id, organization_id, title, status, completed_at, created_at, updated_at)
               VALUES (?, ?, 'Assessment', 'completed', ?::timestamptz, ?::timestamptz, ?::timestamptz)""",
            assessmentId, orgId, completedAt, completedAt, completedAt
        )

        val maturityLevel = ScoringService.deriveMaturityLevel(score)
        jdbcTemplate.update(
            """INSERT INTO scores (id, assessment_id, dimension_id, score, max_score, maturity_level)
               VALUES (?, ?, ?, ?, 4.00, ?)""",
            UUID.randomUUID(), assessmentId, dimensionId, score, maturityLevel
        )
    }

    @Test
    fun `returns progress entries ordered by completed_at`() {
        val entries = progressService.getProgress(orgId, null)

        assertEquals(3, entries.size)
        assertEquals(assessment1Id, entries[0].assessmentId)
        assertEquals(assessment2Id, entries[1].assessmentId)
        assertEquals(assessment3Id, entries[2].assessmentId)
    }

    @Test
    fun `first assessment has null previous_score and null delta`() {
        val entries = progressService.getProgress(orgId, null)

        val first = entries[0]
        assertEquals(BigDecimal("1.50"), first.score)
        assertNull(first.previousScore)
        assertNull(first.delta)
    }

    @Test
    fun `second assessment has correct previous_score and delta`() {
        val entries = progressService.getProgress(orgId, null)

        val second = entries[1]
        assertEquals(BigDecimal("2.75"), second.score)
        assertEquals(BigDecimal("1.50"), second.previousScore)
        assertEquals(BigDecimal("1.25"), second.delta)
    }

    @Test
    fun `third assessment has correct previous_score and delta`() {
        val entries = progressService.getProgress(orgId, null)

        val third = entries[2]
        assertEquals(BigDecimal("3.50"), third.score)
        assertEquals(BigDecimal("2.75"), third.previousScore)
        assertEquals(BigDecimal("0.75"), third.delta)
    }

    @Test
    fun `filter by dimension slug returns only matching entries`() {
        val entries = progressService.getProgress(orgId, "tooling")
        assertEquals(3, entries.size)
        entries.forEach { assertEquals("tooling", it.dimensionSlug) }

        val noEntries = progressService.getProgress(orgId, "nonexistent-slug")
        assertTrue(noEntries.isEmpty())
    }

    @Test
    fun `returns empty list for org with no completed assessments`() {
        val unknownOrgId = UUID.randomUUID()
        val entries = progressService.getProgress(unknownOrgId, null)
        assertTrue(entries.isEmpty())
    }

    @Test
    fun `populates dimension name and slug correctly`() {
        val entries = progressService.getProgress(orgId, null)

        entries.forEach {
            assertEquals("Tooling", it.dimensionName)
            assertEquals("tooling", it.dimensionSlug)
        }
    }

    @Test
    fun `populates maturity level correctly`() {
        val entries = progressService.getProgress(orgId, null)

        assertEquals("Level 1: Multi-Chat Parallel Workflow", entries[0].maturityLevel)
        assertEquals("Level 3: Multi-Agent with Automated Review", entries[1].maturityLevel)
        assertEquals("Level 4: Automated Workflow Pipeline", entries[2].maturityLevel)
    }
}
