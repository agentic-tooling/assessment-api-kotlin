package com.agentictooling.amm.scoring

import com.agentictooling.amm.assessment.*
import com.agentictooling.amm.assessment.AssessmentStatus
import com.agentictooling.amm.common.IllegalAssessmentStateException
import com.agentictooling.amm.common.MissingQuestionsException
import com.agentictooling.amm.dimension.Dimension
import com.agentictooling.amm.dimension.DimensionRepository
import com.agentictooling.amm.dimension.Question
import com.agentictooling.amm.dimension.QuestionRepository
import io.mockk.*
import io.mockk.junit5.MockKExtension
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import java.math.BigDecimal
import java.time.Instant
import java.util.*

@ExtendWith(MockKExtension::class)
class ScoringServiceTest {

    private val assessmentRepository: AssessmentRepository = mockk()
    private val responseRepository: ResponseRepository = mockk()
    private val questionRepository: QuestionRepository = mockk()
    private val dimensionRepository: DimensionRepository = mockk()
    private val scoreRepository: ScoreRepository = mockk()

    private lateinit var scoringService: ScoringService

    @BeforeEach
    fun setUp() {
        scoringService = ScoringService(
            assessmentRepository,
            responseRepository,
            questionRepository,
            dimensionRepository,
            scoreRepository
        )
    }

    @Nested
    inner class DeriveMaturityLevel {

        @Test
        fun `score 0_00 returns Level 0 Basic Prompt Loop`() {
            assertEquals("Level 0: Basic Prompt Loop", ScoringService.deriveMaturityLevel(BigDecimal("0.00")))
        }

        @Test
        fun `score 0_49 returns Level 0 Basic Prompt Loop`() {
            assertEquals("Level 0: Basic Prompt Loop", ScoringService.deriveMaturityLevel(BigDecimal("0.49")))
        }

        @Test
        fun `score 0_50 returns Level 1 Multi-Chat Parallel Workflow`() {
            assertEquals("Level 1: Multi-Chat Parallel Workflow", ScoringService.deriveMaturityLevel(BigDecimal("0.50")))
        }

        @Test
        fun `score 1_49 returns Level 1 Multi-Chat Parallel Workflow`() {
            assertEquals("Level 1: Multi-Chat Parallel Workflow", ScoringService.deriveMaturityLevel(BigDecimal("1.49")))
        }

        @Test
        fun `score 1_50 returns Level 2 Single Agent Orchestration`() {
            assertEquals("Level 2: Single Agent Orchestration", ScoringService.deriveMaturityLevel(BigDecimal("1.50")))
        }

        @Test
        fun `score 2_49 returns Level 2 Single Agent Orchestration`() {
            assertEquals("Level 2: Single Agent Orchestration", ScoringService.deriveMaturityLevel(BigDecimal("2.49")))
        }

        @Test
        fun `score 2_50 returns Level 3 Multi-Agent with Automated Review`() {
            assertEquals("Level 3: Multi-Agent with Automated Review", ScoringService.deriveMaturityLevel(BigDecimal("2.50")))
        }

        @Test
        fun `score 3_49 returns Level 3 Multi-Agent with Automated Review`() {
            assertEquals("Level 3: Multi-Agent with Automated Review", ScoringService.deriveMaturityLevel(BigDecimal("3.49")))
        }

        @Test
        fun `score 3_50 returns Level 4 Automated Workflow Pipeline`() {
            assertEquals("Level 4: Automated Workflow Pipeline", ScoringService.deriveMaturityLevel(BigDecimal("3.50")))
        }

        @Test
        fun `score 4_00 returns Level 4 Automated Workflow Pipeline`() {
            assertEquals("Level 4: Automated Workflow Pipeline", ScoringService.deriveMaturityLevel(BigDecimal("4.00")))
        }
    }

    @Nested
    inner class CompleteAssessment {

        private val assessmentId = UUID.randomUUID()
        private val orgId = UUID.randomUUID()
        private val dim1Id = UUID.randomUUID()
        private val dim2Id = UUID.randomUUID()
        private val q1Id = UUID.randomUUID()
        private val q2Id = UUID.randomUUID()
        private val q3Id = UUID.randomUUID()

        private val assessment = Assessment(
            id = assessmentId,
            organizationId = orgId,
            status = AssessmentStatus.IN_PROGRESS,
            createdAt = Instant.now(),
            updatedAt = Instant.now()
        )

        private val dim1 = Dimension(id = dim1Id, name = "Tooling", slug = "tooling", sortOrder = 1)
        private val dim2 = Dimension(id = dim2Id, name = "Autonomy", slug = "autonomy", sortOrder = 2)

        private val q1 = Question(
            id = q1Id, dimensionId = dim1Id, text = "Q1",
            weight = BigDecimal("1.00"), choices = "[]", sortOrder = 1, active = true
        )
        private val q2 = Question(
            id = q2Id, dimensionId = dim1Id, text = "Q2",
            weight = BigDecimal("2.00"), choices = "[]", sortOrder = 2, active = true
        )
        private val q3 = Question(
            id = q3Id, dimensionId = dim2Id, text = "Q3",
            weight = BigDecimal("1.00"), choices = "[]", sortOrder = 1, active = true
        )

        @Test
        fun `throws NoSuchElementException when assessment not found`() {
            every { assessmentRepository.findById(assessmentId) } returns Optional.empty()

            assertThrows<NoSuchElementException> {
                scoringService.completeAssessment(assessmentId)
            }
        }

        @Test
        fun `throws IllegalAssessmentStateException when assessment is not in_progress`() {
            val draftAssessment = assessment.copy(status = AssessmentStatus.DRAFT)
            every { assessmentRepository.findById(assessmentId) } returns Optional.of(draftAssessment)

            val exception = assertThrows<IllegalAssessmentStateException> {
                scoringService.completeAssessment(assessmentId)
            }
            assertTrue(exception.message!!.contains("draft"))
        }

        @Test
        fun `throws IllegalAssessmentStateException when assessment is completed`() {
            val completedAssessment = assessment.copy(status = AssessmentStatus.COMPLETED)
            every { assessmentRepository.findById(assessmentId) } returns Optional.of(completedAssessment)

            assertThrows<IllegalAssessmentStateException> {
                scoringService.completeAssessment(assessmentId)
            }
        }

        @Test
        fun `throws MissingQuestionsException when not all questions answered`() {
            every { assessmentRepository.findById(assessmentId) } returns Optional.of(assessment)
            every { dimensionRepository.findAllByOrderBySortOrder() } returns listOf(dim1, dim2)
            every { questionRepository.findByDimensionIdAndActiveTrue(dim1Id) } returns listOf(q1, q2)
            every { questionRepository.findByDimensionIdAndActiveTrue(dim2Id) } returns listOf(q3)

            // Only answer q1 -- missing q2 and q3
            val resp1 = Response(id = UUID.randomUUID(), assessmentId = assessmentId, questionId = q1Id, value = 3)
            every { responseRepository.findByAssessmentId(assessmentId) } returns listOf(resp1)

            val exception = assertThrows<MissingQuestionsException> {
                scoringService.completeAssessment(assessmentId)
            }
            assertTrue(exception.missingQuestionIds.containsAll(listOf(q2Id, q3Id)))
            assertEquals(2, exception.missingQuestionIds.size)
        }

        @Test
        fun `calculates weighted dimension scores correctly`() {
            every { assessmentRepository.findById(assessmentId) } returns Optional.of(assessment)
            every { dimensionRepository.findAllByOrderBySortOrder() } returns listOf(dim1, dim2)
            every { questionRepository.findByDimensionIdAndActiveTrue(dim1Id) } returns listOf(q1, q2)
            every { questionRepository.findByDimensionIdAndActiveTrue(dim2Id) } returns listOf(q3)

            // dim1: q1 weight=1.00 value=2, q2 weight=2.00 value=4
            // dim1 score = (2*1.00 + 4*2.00) / (1.00 + 2.00) = 10/3 = 3.33
            // dim2: q3 weight=1.00 value=1
            // dim2 score = 1.00
            // overall = (3.33 + 1.00) / 2 = 2.17 (rounded)
            val resp1 = Response(id = UUID.randomUUID(), assessmentId = assessmentId, questionId = q1Id, value = 2)
            val resp2 = Response(id = UUID.randomUUID(), assessmentId = assessmentId, questionId = q2Id, value = 4)
            val resp3 = Response(id = UUID.randomUUID(), assessmentId = assessmentId, questionId = q3Id, value = 1)
            every { responseRepository.findByAssessmentId(assessmentId) } returns listOf(resp1, resp2, resp3)

            val savedScores = mutableListOf<Score>()
            every { scoreRepository.save(capture(savedScores)) } answers { firstArg() }

            val completedAssessment = assessment.copy(status = AssessmentStatus.COMPLETED, completedAt = Instant.now())
            every { assessmentRepository.save(match { it.status == AssessmentStatus.COMPLETED }) } returns completedAssessment

            val result = scoringService.completeAssessment(assessmentId)

            assertEquals(AssessmentStatus.COMPLETED, result.status)

            // 3 scores: dim1, dim2, overall
            assertEquals(3, savedScores.size)

            // dim1 score = 3.33
            val dim1Score = savedScores.first { it.dimensionId == dim1Id }
            assertEquals(BigDecimal("3.33"), dim1Score.score)
            assertEquals("Level 3: Multi-Agent with Automated Review", dim1Score.maturityLevel)

            // dim2 score = 1.00
            val dim2Score = savedScores.first { it.dimensionId == dim2Id }
            assertEquals(BigDecimal("1.00"), dim2Score.score)
            assertEquals("Level 1: Multi-Chat Parallel Workflow", dim2Score.maturityLevel)

            // overall = (3.33 + 1.00) / 2 = 2.17 (rounded HALF_UP)
            val overallScore = savedScores.first { it.dimensionId == null }
            assertEquals(BigDecimal("2.17"), overallScore.score)
            assertEquals("Level 2: Single Agent Orchestration", overallScore.maturityLevel)
        }

        @Test
        fun `overall score is average of dimension scores`() {
            every { assessmentRepository.findById(assessmentId) } returns Optional.of(assessment)
            every { dimensionRepository.findAllByOrderBySortOrder() } returns listOf(dim1, dim2)
            every { questionRepository.findByDimensionIdAndActiveTrue(dim1Id) } returns listOf(q1)
            every { questionRepository.findByDimensionIdAndActiveTrue(dim2Id) } returns listOf(q3)

            // dim1: q1 weight=1, value=4 => score=4.00
            // dim2: q3 weight=1, value=0 => score=0.00
            // overall = (4.00 + 0.00) / 2 = 2.00
            val resp1 = Response(id = UUID.randomUUID(), assessmentId = assessmentId, questionId = q1Id, value = 4)
            val resp3 = Response(id = UUID.randomUUID(), assessmentId = assessmentId, questionId = q3Id, value = 0)
            every { responseRepository.findByAssessmentId(assessmentId) } returns listOf(resp1, resp3)

            val savedScores = mutableListOf<Score>()
            every { scoreRepository.save(capture(savedScores)) } answers { firstArg() }
            every { assessmentRepository.save(any()) } answers { firstArg() }

            scoringService.completeAssessment(assessmentId)

            val overallScore = savedScores.first { it.dimensionId == null }
            assertEquals(BigDecimal("2.00"), overallScore.score)
        }

        @Test
        fun `sets maxScore to 4_00 for all scores`() {
            every { assessmentRepository.findById(assessmentId) } returns Optional.of(assessment)
            every { dimensionRepository.findAllByOrderBySortOrder() } returns listOf(dim1)
            every { questionRepository.findByDimensionIdAndActiveTrue(dim1Id) } returns listOf(q1)

            val resp1 = Response(id = UUID.randomUUID(), assessmentId = assessmentId, questionId = q1Id, value = 3)
            every { responseRepository.findByAssessmentId(assessmentId) } returns listOf(resp1)

            val savedScores = mutableListOf<Score>()
            every { scoreRepository.save(capture(savedScores)) } answers { firstArg() }
            every { assessmentRepository.save(any()) } answers { firstArg() }

            scoringService.completeAssessment(assessmentId)

            savedScores.forEach { score ->
                assertEquals(BigDecimal("4.00"), score.maxScore)
            }
        }

        @Test
        fun `updates assessment status to completed`() {
            every { assessmentRepository.findById(assessmentId) } returns Optional.of(assessment)
            every { dimensionRepository.findAllByOrderBySortOrder() } returns listOf(dim1)
            every { questionRepository.findByDimensionIdAndActiveTrue(dim1Id) } returns listOf(q1)

            val resp1 = Response(id = UUID.randomUUID(), assessmentId = assessmentId, questionId = q1Id, value = 4)
            every { responseRepository.findByAssessmentId(assessmentId) } returns listOf(resp1)
            every { scoreRepository.save(any()) } answers { firstArg() }

            val savedAssessment = slot<Assessment>()
            every { assessmentRepository.save(capture(savedAssessment)) } answers { firstArg() }

            scoringService.completeAssessment(assessmentId)

            assertEquals(AssessmentStatus.COMPLETED, savedAssessment.captured.status)
            assertNotNull(savedAssessment.captured.completedAt)
        }
    }
}
