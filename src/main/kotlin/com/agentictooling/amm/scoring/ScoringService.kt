package com.agentictooling.amm.scoring

import com.agentictooling.amm.assessment.Assessment
import com.agentictooling.amm.assessment.AssessmentRepository
import com.agentictooling.amm.assessment.AssessmentStatus
import com.agentictooling.amm.assessment.ResponseRepository
import com.agentictooling.amm.assessment.Score
import com.agentictooling.amm.assessment.ScoreRepository
import com.agentictooling.amm.common.IllegalAssessmentStateException
import com.agentictooling.amm.common.MissingQuestionsException
import com.agentictooling.amm.dimension.DimensionRepository
import com.agentictooling.amm.dimension.Question
import com.agentictooling.amm.dimension.QuestionRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.util.UUID

@Service
class ScoringService(
    private val assessmentRepository: AssessmentRepository,
    private val responseRepository: ResponseRepository,
    private val questionRepository: QuestionRepository,
    private val dimensionRepository: DimensionRepository,
    private val scoreRepository: ScoreRepository
) {

    /**
     * Completes an assessment by validating all active questions have responses,
     * computing per-dimension and overall scores, and updating the assessment status.
     *
     * The entire operation runs in a single transaction so that partial failures
     * leave the database in a consistent state.
     */
    @Transactional
    fun completeAssessment(assessmentId: UUID): Assessment {
        // 1. Validate assessment exists and is in_progress
        val assessment = assessmentRepository.findById(assessmentId)
            .orElseThrow { NoSuchElementException("Assessment not found with id: $assessmentId") }

        if (assessment.status != AssessmentStatus.IN_PROGRESS) {
            throw IllegalAssessmentStateException(
                "Assessment must be in_progress to complete, but current status is '${assessment.status.toDb()}'"
            )
        }

        // 2. Get all active questions
        val allActiveQuestions = mutableListOf<Question>()
        val dimensions = dimensionRepository.findAllByOrderBySortOrder()
        val questionsByDimension = mutableMapOf<UUID, List<Question>>()

        for (dimension in dimensions) {
            val questions = questionRepository.findByDimensionIdAndActiveTrue(requireNotNull(dimension.id) { "Dimension ID must not be null" })
            if (questions.isNotEmpty()) {
                questionsByDimension[dimension.id] = questions
                allActiveQuestions.addAll(questions)
            }
        }

        // 3. Get all responses for this assessment
        val responses = responseRepository.findByAssessmentId(assessmentId)
        val responsesByQuestionId = responses.associateBy { it.questionId }

        // 4. Validate ALL active questions have responses
        val missingQuestionIds = allActiveQuestions
            .filter { requireNotNull(it.id) { "Question ID must not be null" } !in responsesByQuestionId }
            .map { requireNotNull(it.id) { "Question ID must not be null" } }

        if (missingQuestionIds.isNotEmpty()) {
            throw MissingQuestionsException(missingQuestionIds)
        }

        // 5. Calculate per-dimension scores
        val dimensionScores = mutableListOf<BigDecimal>()

        for ((dimensionId, questions) in questionsByDimension) {
            val weightedSum = questions.fold(BigDecimal.ZERO) { acc, question ->
                val questionId = requireNotNull(question.id) { "Question ID must not be null" }
                val response = requireNotNull(responsesByQuestionId[questionId]) { "Response must exist for question $questionId" }
                acc + (BigDecimal(response.value) * question.weight)
            }
            val totalWeight = questions.fold(BigDecimal.ZERO) { acc, question ->
                acc + question.weight
            }

            val dimensionScore = weightedSum.divide(totalWeight, 2, RoundingMode.HALF_UP)
            val maturityLevel = deriveMaturityLevel(dimensionScore)
            val maxScore = BigDecimal("4.00")

            scoreRepository.save(
                Score(
                    assessmentId = assessmentId,
                    dimensionId = dimensionId,
                    score = dimensionScore,
                    maxScore = maxScore,
                    maturityLevel = maturityLevel
                )
            )

            dimensionScores.add(dimensionScore)
        }

        // 6. Calculate overall score = AVG of all dimension scores
        val overallScore = if (dimensionScores.isNotEmpty()) {
            dimensionScores.fold(BigDecimal.ZERO) { acc, s -> acc + s }
                .divide(BigDecimal(dimensionScores.size), 2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }

        val overallMaturityLevel = deriveMaturityLevel(overallScore)

        scoreRepository.save(
            Score(
                assessmentId = assessmentId,
                dimensionId = null,
                score = overallScore,
                maxScore = BigDecimal("4.00"),
                maturityLevel = overallMaturityLevel
            )
        )

        // 7. Update assessment status to completed
        val completedAssessment = assessmentRepository.save(
            assessment.copy(
                status = AssessmentStatus.COMPLETED,
                completedAt = Instant.now(),
                updatedAt = Instant.now()
            )
        )

        return completedAssessment
    }

    companion object {
        /**
         * Maps a numeric score to the AMM maturity level label.
         *
         * | Score Range  | Level                                    |
         * |-------------|------------------------------------------|
         * | 0.00 - 0.49 | Level 0: Basic Prompt Loop               |
         * | 0.50 - 1.49 | Level 1: Multi-Chat Parallel Workflow    |
         * | 1.50 - 2.49 | Level 2: Single Agent Orchestration      |
         * | 2.50 - 3.49 | Level 3: Multi-Agent with Automated Review |
         * | 3.50 - 4.00 | Level 4: Automated Workflow Pipeline     |
         */
        fun deriveMaturityLevel(score: BigDecimal): String = when {
            score < BigDecimal("0.50") -> "Level 0: Basic Prompt Loop"
            score < BigDecimal("1.50") -> "Level 1: Multi-Chat Parallel Workflow"
            score < BigDecimal("2.50") -> "Level 2: Single Agent Orchestration"
            score < BigDecimal("3.50") -> "Level 3: Multi-Agent with Automated Review"
            else -> "Level 4: Automated Workflow Pipeline"
        }
    }
}
