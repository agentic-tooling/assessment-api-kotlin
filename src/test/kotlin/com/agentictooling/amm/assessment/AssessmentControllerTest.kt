package com.agentictooling.amm.assessment

import com.fasterxml.jackson.databind.ObjectMapper
import com.ninjasquad.springmockk.MockkBean
import com.agentictooling.amm.auth.JwtService
import com.agentictooling.amm.auth.UserDetailsImpl
import com.agentictooling.amm.config.RateLimitConfig
import com.agentictooling.amm.config.SecurityConfig
import com.agentictooling.amm.assessment.AssessmentStatus
import com.agentictooling.amm.scoring.ScoringService
import io.mockk.every
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.math.BigDecimal
import java.time.Instant
import java.util.*

@WebMvcTest(AssessmentController::class)
@Import(SecurityConfig::class, RateLimitConfig::class)
class AssessmentControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @MockkBean
    private lateinit var assessmentRepository: AssessmentRepository

    @MockkBean
    private lateinit var responseRepository: ResponseRepository

    @MockkBean
    private lateinit var scoreRepository: ScoreRepository

    @MockkBean
    private lateinit var scoringService: ScoringService

    @MockkBean
    private lateinit var jwtService: JwtService

    private val orgId = UUID.randomUUID()
    private val assessmentId = UUID.randomUUID()
    private val questionId = UUID.randomUUID()
    private val dimensionId = UUID.randomUUID()

    private val testAssessment = Assessment(
        id = assessmentId,
        organizationId = orgId,
        title = "Q1 2026 Review",
        status = AssessmentStatus.IN_PROGRESS,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T00:00:00Z")
    )

    private fun adminUser() = UserDetailsImpl(
        userId = UUID.randomUUID(),
        email = "admin@example.com",
        roles = listOf("ADMIN"),
        orgIds = emptyList()
    )

    private fun userWithOrg(vararg orgIds: UUID) = UserDetailsImpl(
        userId = UUID.randomUUID(),
        email = "user@example.com",
        roles = listOf("USER"),
        orgIds = orgIds.toList()
    )

    @Nested
    inner class CreateAssessment {

        @Test
        fun `create assessment returns 201`() {
            val request = CreateAssessmentRequest(title = "Q1 2026 Review")

            every { assessmentRepository.save(any()) } returns testAssessment.copy(status = AssessmentStatus.DRAFT)

            mockMvc.post("/api/v1/organizations/$orgId/assessments") {
                with(user(userWithOrg(orgId)))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isCreated() }
                jsonPath("$.organizationId") { value(orgId.toString()) }
                jsonPath("$.status") { value("draft") }
            }
        }

        @Test
        fun `create assessment without body returns 201`() {
            every { assessmentRepository.save(any()) } returns testAssessment.copy(title = null, status = AssessmentStatus.DRAFT)

            mockMvc.post("/api/v1/organizations/$orgId/assessments") {
                with(user(userWithOrg(orgId)))
                contentType = MediaType.APPLICATION_JSON
                content = "{}"
            }.andExpect {
                status { isCreated() }
            }
        }

        @Test
        fun `user without org access cannot create assessment`() {
            val otherOrgId = UUID.randomUUID()
            val request = CreateAssessmentRequest(title = "Test")

            mockMvc.post("/api/v1/organizations/$orgId/assessments") {
                with(user(userWithOrg(otherOrgId)))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isForbidden() }
            }
        }
    }

    @Nested
    inner class GetAssessment {

        @Test
        fun `get assessment by ID returns detail with responses`() {
            val testResponse = Response(
                id = UUID.randomUUID(),
                assessmentId = assessmentId,
                questionId = questionId,
                value = 3,
                notes = "Some notes",
                createdAt = Instant.parse("2026-01-01T00:00:00Z")
            )

            every { assessmentRepository.findById(assessmentId) } returns Optional.of(testAssessment)
            every { responseRepository.findByAssessmentId(assessmentId) } returns listOf(testResponse)

            mockMvc.get("/api/v1/assessments/$assessmentId") {
                with(user(userWithOrg(orgId)))
            }.andExpect {
                status { isOk() }
                jsonPath("$.id") { value(assessmentId.toString()) }
                jsonPath("$.responses.length()") { value(1) }
                jsonPath("$.responses[0].value") { value(3) }
            }
        }

        @Test
        fun `get non-existent assessment returns 404`() {
            val unknownId = UUID.randomUUID()
            every { assessmentRepository.findById(unknownId) } returns Optional.empty()

            mockMvc.get("/api/v1/assessments/$unknownId") {
                with(user(userWithOrg(orgId)))
            }.andExpect {
                status { isNotFound() }
            }
        }

        @Test
        fun `user without org access cannot get assessment`() {
            val otherOrgId = UUID.randomUUID()
            every { assessmentRepository.findById(assessmentId) } returns Optional.of(testAssessment)

            mockMvc.get("/api/v1/assessments/$assessmentId") {
                with(user(userWithOrg(otherOrgId)))
            }.andExpect {
                status { isForbidden() }
            }
        }
    }

    @Nested
    inner class SubmitResponses {

        @Test
        fun `submit responses to in_progress assessment returns 200`() {
            val requests = listOf(
                SubmitResponseRequest(questionId = questionId, value = 4, notes = "Good")
            )
            val savedResponse = Response(
                id = UUID.randomUUID(),
                assessmentId = assessmentId,
                questionId = questionId,
                value = 4,
                notes = "Good",
                createdAt = Instant.now()
            )

            every { assessmentRepository.findById(assessmentId) } returns Optional.of(testAssessment)
            every { responseRepository.findByAssessmentIdAndQuestionId(assessmentId, questionId) } returns null
            every { responseRepository.save(any()) } returns savedResponse

            mockMvc.post("/api/v1/assessments/$assessmentId/responses") {
                with(user(userWithOrg(orgId)))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(requests)
            }.andExpect {
                status { isOk() }
                jsonPath("$.length()") { value(1) }
                jsonPath("$[0].value") { value(4) }
            }
        }

        @Test
        fun `submit responses to draft assessment transitions to in_progress`() {
            val draftAssessment = testAssessment.copy(status = AssessmentStatus.DRAFT)
            val requests = listOf(
                SubmitResponseRequest(questionId = questionId, value = 3)
            )
            val savedResponse = Response(
                id = UUID.randomUUID(),
                assessmentId = assessmentId,
                questionId = questionId,
                value = 3,
                createdAt = Instant.now()
            )

            every { assessmentRepository.findById(assessmentId) } returns Optional.of(draftAssessment)
            every { responseRepository.findByAssessmentIdAndQuestionId(assessmentId, questionId) } returns null
            every { responseRepository.save(any()) } returns savedResponse
            every { assessmentRepository.save(match { it.status == AssessmentStatus.IN_PROGRESS }) } returns
                draftAssessment.copy(status = AssessmentStatus.IN_PROGRESS)

            mockMvc.post("/api/v1/assessments/$assessmentId/responses") {
                with(user(userWithOrg(orgId)))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(requests)
            }.andExpect {
                status { isOk() }
            }
        }

        @Test
        fun `submit responses to completed assessment returns 409`() {
            val completedAssessment = testAssessment.copy(status = AssessmentStatus.COMPLETED)
            val requests = listOf(
                SubmitResponseRequest(questionId = questionId, value = 3)
            )

            every { assessmentRepository.findById(assessmentId) } returns Optional.of(completedAssessment)

            mockMvc.post("/api/v1/assessments/$assessmentId/responses") {
                with(user(userWithOrg(orgId)))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(requests)
            }.andExpect {
                status { isConflict() }
            }
        }

        @Test
        fun `upsert existing response updates value`() {
            val existingResponse = Response(
                id = UUID.randomUUID(),
                assessmentId = assessmentId,
                questionId = questionId,
                value = 2,
                createdAt = Instant.now()
            )
            val updatedResponse = existingResponse.copy(value = 4, notes = "Updated")
            val requests = listOf(
                SubmitResponseRequest(questionId = questionId, value = 4, notes = "Updated")
            )

            every { assessmentRepository.findById(assessmentId) } returns Optional.of(testAssessment)
            every { responseRepository.findByAssessmentIdAndQuestionId(assessmentId, questionId) } returns existingResponse
            every { responseRepository.save(any()) } returns updatedResponse

            mockMvc.post("/api/v1/assessments/$assessmentId/responses") {
                with(user(userWithOrg(orgId)))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(requests)
            }.andExpect {
                status { isOk() }
                jsonPath("$[0].value") { value(4) }
            }
        }
    }

    @Nested
    inner class CompleteAssessment {

        @Test
        fun `complete assessment triggers scoring and returns 200`() {
            val completedAssessment = testAssessment.copy(
                status = AssessmentStatus.COMPLETED,
                completedAt = Instant.now()
            )

            every { assessmentRepository.findById(assessmentId) } returns Optional.of(testAssessment)
            every { scoringService.completeAssessment(assessmentId) } returns completedAssessment

            mockMvc.post("/api/v1/assessments/$assessmentId/complete") {
                with(user(userWithOrg(orgId)))
            }.andExpect {
                status { isOk() }
                jsonPath("$.status") { value("completed") }
            }
        }

        @Test
        fun `complete assessment requires org access`() {
            val otherOrgId = UUID.randomUUID()
            every { assessmentRepository.findById(assessmentId) } returns Optional.of(testAssessment)

            mockMvc.post("/api/v1/assessments/$assessmentId/complete") {
                with(user(userWithOrg(otherOrgId)))
            }.andExpect {
                status { isForbidden() }
            }
        }
    }

    @Nested
    inner class GetScores {

        @Test
        fun `get scores after completion returns scores`() {
            val dimScore = Score(
                id = UUID.randomUUID(),
                assessmentId = assessmentId,
                dimensionId = dimensionId,
                score = BigDecimal("3.50"),
                maxScore = BigDecimal("4.00"),
                maturityLevel = "Level 4: Automated Workflow Pipeline",
                createdAt = Instant.now()
            )
            val overallScore = Score(
                id = UUID.randomUUID(),
                assessmentId = assessmentId,
                dimensionId = null,
                score = BigDecimal("3.50"),
                maxScore = BigDecimal("4.00"),
                maturityLevel = "Level 4: Automated Workflow Pipeline",
                createdAt = Instant.now()
            )

            every { assessmentRepository.findById(assessmentId) } returns Optional.of(testAssessment)
            every { scoreRepository.findByAssessmentId(assessmentId) } returns listOf(dimScore, overallScore)

            mockMvc.get("/api/v1/assessments/$assessmentId/scores") {
                with(user(userWithOrg(orgId)))
            }.andExpect {
                status { isOk() }
                jsonPath("$.length()") { value(2) }
                jsonPath("$[0].score") { value(3.50) }
                jsonPath("$[0].maturityLevel") { value("Level 4: Automated Workflow Pipeline") }
            }
        }

        @Test
        fun `get scores requires org access`() {
            val otherOrgId = UUID.randomUUID()
            every { assessmentRepository.findById(assessmentId) } returns Optional.of(testAssessment)

            mockMvc.get("/api/v1/assessments/$assessmentId/scores") {
                with(user(userWithOrg(otherOrgId)))
            }.andExpect {
                status { isForbidden() }
            }
        }
    }

    @Nested
    inner class ListByOrganization {

        @Test
        fun `list assessments for org the user belongs to`() {
            every { assessmentRepository.findByOrganizationId(orgId) } returns listOf(testAssessment)

            mockMvc.get("/api/v1/organizations/$orgId/assessments") {
                with(user(userWithOrg(orgId)))
            }.andExpect {
                status { isOk() }
                jsonPath("$.length()") { value(1) }
                jsonPath("$[0].id") { value(assessmentId.toString()) }
            }
        }

        @Test
        fun `list assessments denied for wrong org`() {
            val otherOrgId = UUID.randomUUID()

            mockMvc.get("/api/v1/organizations/$orgId/assessments") {
                with(user(userWithOrg(otherOrgId)))
            }.andExpect {
                status { isForbidden() }
            }
        }
    }
}
