package com.agentictooling.amm

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestMethodOrder
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class AssessmentWorkflowIntegrationTest {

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

        // Shared state across ordered tests
        private var accessToken: String = ""
        private var adminAccessToken: String = ""
        private var organizationId: String = ""
        private var dimensionId: String = ""
        private var question1Id: String = ""
        private var question2Id: String = ""
        private var assessmentId: String = ""
        private var userId: String = ""
    }

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    private fun authHeader(token: String) = "Bearer $token"

    private fun extractJson(result: MvcResult): Map<String, Any> {
        return objectMapper.readValue(result.response.contentAsString)
    }

    // -----------------------------------------------------------------------
    // Step 1: Register a regular user
    // -----------------------------------------------------------------------
    @Test
    @Order(1)
    fun `step 1 - register a user`() {
        val request = mapOf(
            "email" to "testuser@example.com",
            "password" to "password123"
        )

        val result = mockMvc.post("/api/v1/auth/register") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(request)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.accessToken") { exists() }
            jsonPath("$.refreshToken") { exists() }
            jsonPath("$.expiresIn") { exists() }
        }.andReturn()

        val json = extractJson(result)
        accessToken = json["accessToken"] as String
        assertFalse(accessToken.isBlank())
    }

    // -----------------------------------------------------------------------
    // Step 2: Create an admin user (directly in DB, then login)
    // -----------------------------------------------------------------------
    @Test
    @Order(2)
    fun `step 2 - register an admin user and promote via DB`() {
        // Register admin
        val request = mapOf(
            "email" to "admin@example.com",
            "password" to "adminpass123"
        )

        mockMvc.post("/api/v1/auth/register") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(request)
        }.andExpect {
            status { isCreated() }
        }

        // Promote to ADMIN in DB
        jdbcTemplate.update("UPDATE users SET roles = '{ADMIN}' WHERE email = 'admin@example.com'")

        // Login as admin to get fresh token with ADMIN role
        val loginRequest = mapOf(
            "email" to "admin@example.com",
            "password" to "adminpass123"
        )

        val result = mockMvc.post("/api/v1/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(loginRequest)
        }.andExpect {
            status { isOk() }
        }.andReturn()

        val json = extractJson(result)
        adminAccessToken = json["accessToken"] as String
        assertFalse(adminAccessToken.isBlank())
    }

    // -----------------------------------------------------------------------
    // Step 3: Create an organization (as admin)
    // -----------------------------------------------------------------------
    @Test
    @Order(3)
    fun `step 3 - create organization as admin`() {
        val request = mapOf(
            "name" to "Acme Corp",
            "slug" to "acme-corp",
            "description" to "A test organization for integration tests"
        )

        val result = mockMvc.post("/api/v1/organizations") {
            header("Authorization", authHeader(adminAccessToken))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(request)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.name") { value("Acme Corp") }
            jsonPath("$.slug") { value("acme-corp") }
        }.andReturn()

        val json = extractJson(result)
        organizationId = json["id"] as String
        assertFalse(organizationId.isBlank())

        // Link the regular user to this organization
        val userIdResult = jdbcTemplate.queryForObject(
            "SELECT id FROM users WHERE email = 'testuser@example.com'",
            java.util.UUID::class.java
        )
        userId = userIdResult.toString()
        jdbcTemplate.update(
            "INSERT INTO user_organizations (user_id, organization_id) VALUES (?, ?::uuid)",
            userIdResult,
            java.util.UUID.fromString(organizationId)
        )

        // Re-login user to get token with orgIds
        val loginRequest = mapOf(
            "email" to "testuser@example.com",
            "password" to "password123"
        )
        val loginResult = mockMvc.post("/api/v1/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(loginRequest)
        }.andExpect {
            status { isOk() }
        }.andReturn()

        val loginJson = extractJson(loginResult)
        accessToken = loginJson["accessToken"] as String
    }

    // -----------------------------------------------------------------------
    // Step 4: Create a dimension and questions (as admin)
    // -----------------------------------------------------------------------
    @Test
    @Order(4)
    fun `step 4 - create dimension and questions as admin`() {
        // Create dimension
        val dimRequest = mapOf(
            "name" to "Tooling Maturity",
            "slug" to "tooling-maturity",
            "description" to "How mature is the org's tooling",
            "sortOrder" to 1
        )

        val dimResult = mockMvc.post("/api/v1/dimensions") {
            header("Authorization", authHeader(adminAccessToken))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(dimRequest)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.name") { value("Tooling Maturity") }
        }.andReturn()

        val dimJson = extractJson(dimResult)
        dimensionId = dimJson["id"] as String

        // Create question 1
        val q1Request = mapOf(
            "text" to "What level of CI/CD automation exists?",
            "weight" to 1.0,
            "choices" to listOf(
                mapOf("value" to 0, "label" to "Basic Prompt Loop"),
                mapOf("value" to 1, "label" to "Multi-Chat Parallel Workflow"),
                mapOf("value" to 2, "label" to "Single Agent Orchestration"),
                mapOf("value" to 3, "label" to "Multi-Agent with Automated Review"),
                mapOf("value" to 4, "label" to "Automated Workflow Pipeline")
            ),
            "sortOrder" to 1
        )

        val q1Result = mockMvc.post("/api/v1/dimensions/$dimensionId/questions") {
            header("Authorization", authHeader(adminAccessToken))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(q1Request)
        }.andExpect {
            status { isCreated() }
        }.andReturn()

        val q1Json = extractJson(q1Result)
        question1Id = q1Json["id"] as String

        // Create question 2
        val q2Request = mapOf(
            "text" to "How is observability instrumented?",
            "weight" to 2.0,
            "choices" to listOf(
                mapOf("value" to 0, "label" to "Basic Prompt Loop"),
                mapOf("value" to 1, "label" to "Multi-Chat Parallel Workflow"),
                mapOf("value" to 2, "label" to "Single Agent Orchestration"),
                mapOf("value" to 3, "label" to "Multi-Agent with Automated Review"),
                mapOf("value" to 4, "label" to "Automated Workflow Pipeline")
            ),
            "sortOrder" to 2
        )

        val q2Result = mockMvc.post("/api/v1/dimensions/$dimensionId/questions") {
            header("Authorization", authHeader(adminAccessToken))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(q2Request)
        }.andExpect {
            status { isCreated() }
        }.andReturn()

        val q2Json = extractJson(q2Result)
        question2Id = q2Json["id"] as String
    }

    // -----------------------------------------------------------------------
    // Step 5: Verify dimensions are publicly visible
    // -----------------------------------------------------------------------
    @Test
    @Order(5)
    fun `step 5 - dimensions are publicly visible`() {
        mockMvc.get("/api/v1/dimensions")
            .andExpect {
                status { isOk() }
                jsonPath("$.length()") { value(1) }
                jsonPath("$[0].questions.length()") { value(2) }
            }
    }

    // -----------------------------------------------------------------------
    // Step 6: Create an assessment (as user)
    // -----------------------------------------------------------------------
    @Test
    @Order(6)
    fun `step 6 - create assessment as user`() {
        val request = mapOf("title" to "Q1 2026 Assessment")

        val result = mockMvc.post("/api/v1/organizations/$organizationId/assessments") {
            header("Authorization", authHeader(accessToken))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(request)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.status") { value("draft") }
            jsonPath("$.title") { value("Q1 2026 Assessment") }
        }.andReturn()

        val json = extractJson(result)
        assessmentId = json["id"] as String
        assertFalse(assessmentId.isBlank())
    }

    // -----------------------------------------------------------------------
    // Step 7: Submit responses (as user)
    // -----------------------------------------------------------------------
    @Test
    @Order(7)
    fun `step 7 - submit responses transitions to in_progress`() {
        val responses = listOf(
            mapOf("questionId" to question1Id, "value" to 3, "notes" to "We have basic CI"),
            mapOf("questionId" to question2Id, "value" to 4, "notes" to "Good monitoring in place")
        )

        mockMvc.post("/api/v1/assessments/$assessmentId/responses") {
            header("Authorization", authHeader(accessToken))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(responses)
        }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(2) }
        }

        // Verify assessment transitioned to in_progress
        mockMvc.get("/api/v1/assessments/$assessmentId") {
            header("Authorization", authHeader(accessToken))
        }.andExpect {
            status { isOk() }
            jsonPath("$.status") { value("in_progress") }
            jsonPath("$.responses.length()") { value(2) }
        }
    }

    // -----------------------------------------------------------------------
    // Step 8: Complete the assessment (triggers scoring)
    // -----------------------------------------------------------------------
    @Test
    @Order(8)
    fun `step 8 - complete assessment triggers scoring`() {
        mockMvc.post("/api/v1/assessments/$assessmentId/complete") {
            header("Authorization", authHeader(accessToken))
        }.andExpect {
            status { isOk() }
            jsonPath("$.status") { value("completed") }
            jsonPath("$.completedAt") { exists() }
        }
    }

    // -----------------------------------------------------------------------
    // Step 9: Verify scores
    // -----------------------------------------------------------------------
    @Test
    @Order(9)
    fun `step 9 - verify scores after completion`() {
        // q1: weight=1.0, value=3 => weighted=3.0
        // q2: weight=2.0, value=4 => weighted=8.0
        // dimension score = (3.0 + 8.0) / (1.0 + 2.0) = 11/3 = 3.67
        // overall = 3.67 (only one dimension)

        val result = mockMvc.get("/api/v1/assessments/$assessmentId/scores") {
            header("Authorization", authHeader(accessToken))
        }.andExpect {
            status { isOk() }
            // 2 scores: 1 dimension + 1 overall
            jsonPath("$.length()") { value(2) }
        }.andReturn()

        val scores: List<Map<String, Any>> = objectMapper.readValue(result.response.contentAsString)

        // Find dimension score (dimensionId is not null)
        val dimScore = scores.first { it["dimensionId"] != null }
        assertEquals(3.67, (dimScore["score"] as Number).toDouble(), 0.01)
        assertEquals("Level 4: Automated Workflow Pipeline", dimScore["maturityLevel"])

        // Find overall score (dimensionId is null)
        val overallScore = scores.first { it["dimensionId"] == null }
        assertEquals(3.67, (overallScore["score"] as Number).toDouble(), 0.01)
        assertEquals("Level 4: Automated Workflow Pipeline", overallScore["maturityLevel"])
    }

    // -----------------------------------------------------------------------
    // Step 10: Cannot submit responses after completion
    // -----------------------------------------------------------------------
    @Test
    @Order(10)
    fun `step 10 - cannot submit responses to completed assessment`() {
        val responses = listOf(
            mapOf("questionId" to question1Id, "value" to 4)
        )

        mockMvc.post("/api/v1/assessments/$assessmentId/responses") {
            header("Authorization", authHeader(accessToken))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(responses)
        }.andExpect {
            status { isConflict() }
        }
    }

    // -----------------------------------------------------------------------
    // Step 11: Verify health endpoint is public
    // -----------------------------------------------------------------------
    @Test
    @Order(11)
    fun `step 11 - health endpoint is publicly accessible`() {
        mockMvc.get("/health")
            .andExpect {
                status { isOk() }
                jsonPath("$.status") { value("UP") }
            }
    }

    // -----------------------------------------------------------------------
    // Step 12: Refresh token flow
    // -----------------------------------------------------------------------
    @Test
    @Order(12)
    fun `step 12 - refresh token returns new tokens`() {
        // First login to get a refresh token
        val loginRequest = mapOf(
            "email" to "testuser@example.com",
            "password" to "password123"
        )

        val loginResult = mockMvc.post("/api/v1/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(loginRequest)
        }.andExpect {
            status { isOk() }
        }.andReturn()

        val loginJson = extractJson(loginResult)
        val refreshToken = loginJson["refreshToken"] as String

        // Use refresh token
        val refreshRequest = mapOf("refreshToken" to refreshToken)

        mockMvc.post("/api/v1/auth/refresh") {
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(refreshRequest)
        }.andExpect {
            status { isOk() }
            jsonPath("$.accessToken") { exists() }
            jsonPath("$.refreshToken") { exists() }
        }
    }

    // -----------------------------------------------------------------------
    // Step 13: Org scoping - user cannot access other org
    // -----------------------------------------------------------------------
    @Test
    @Order(13)
    fun `step 13 - user cannot access assessments of other org`() {
        // Create another org (as admin) that user does NOT belong to
        val orgRequest = mapOf(
            "name" to "Other Corp",
            "slug" to "other-corp"
        )

        val orgResult = mockMvc.post("/api/v1/organizations") {
            header("Authorization", authHeader(adminAccessToken))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(orgRequest)
        }.andExpect {
            status { isCreated() }
        }.andReturn()

        val otherOrgId = (extractJson(orgResult))["id"] as String

        // User should get 403 trying to create assessment for other org
        mockMvc.post("/api/v1/organizations/$otherOrgId/assessments") {
            header("Authorization", authHeader(accessToken))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("title" to "Unauthorized"))
        }.andExpect {
            status { isForbidden() }
        }
    }
}
