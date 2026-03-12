package com.agentictooling.amm.assessment

import com.agentictooling.amm.auth.UserDetailsImpl
import com.agentictooling.amm.common.IllegalAssessmentStateException
import com.agentictooling.amm.common.verifyOrgAccess
import com.agentictooling.amm.scoring.ScoringService
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

// ---------------------------------------------------------------------------
// DTOs
// ---------------------------------------------------------------------------

data class CreateAssessmentRequest(
    val title: String? = null
)

data class AssessmentResponse(
    val id: UUID,
    val organizationId: UUID,
    val title: String?,
    val status: String,
    val completedAt: Instant?,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    companion object {
        fun from(assessment: Assessment) = AssessmentResponse(
            id = requireNotNull(assessment.id) { "Assessment ID must not be null" },
            organizationId = assessment.organizationId,
            title = assessment.title,
            status = assessment.status.toDb(),
            completedAt = assessment.completedAt,
            createdAt = assessment.createdAt,
            updatedAt = assessment.updatedAt
        )
    }
}

data class AssessmentDetailResponse(
    val id: UUID,
    val organizationId: UUID,
    val title: String?,
    val status: String,
    val completedAt: Instant?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val responses: List<ResponseDto>
) {
    companion object {
        fun from(assessment: Assessment, responses: List<Response>) = AssessmentDetailResponse(
            id = requireNotNull(assessment.id) { "Assessment ID must not be null" },
            organizationId = assessment.organizationId,
            title = assessment.title,
            status = assessment.status.toDb(),
            completedAt = assessment.completedAt,
            createdAt = assessment.createdAt,
            updatedAt = assessment.updatedAt,
            responses = responses.map { ResponseDto.from(it) }
        )
    }
}

data class ResponseDto(
    val id: UUID,
    val questionId: UUID,
    val value: Int,
    val notes: String?,
    val createdAt: Instant
) {
    companion object {
        fun from(response: Response) = ResponseDto(
            id = requireNotNull(response.id) { "Response ID must not be null" },
            questionId = response.questionId,
            value = response.value,
            notes = response.notes,
            createdAt = response.createdAt
        )
    }
}

data class SubmitResponseRequest(
    @field:NotNull(message = "questionId is required")
    val questionId: UUID,

    @field:NotNull(message = "value is required")
    @field:Min(value = 0, message = "value must be between 0 and 4")
    @field:Max(value = 4, message = "value must be between 0 and 4")
    val value: Int,

    val notes: String? = null
)

data class ScoreResponse(
    val id: UUID,
    val dimensionId: UUID?,
    val score: BigDecimal,
    val maxScore: BigDecimal,
    val maturityLevel: String,
    val createdAt: Instant
) {
    companion object {
        fun from(score: Score) = ScoreResponse(
            id = requireNotNull(score.id) { "Score ID must not be null" },
            dimensionId = score.dimensionId,
            score = score.score,
            maxScore = score.maxScore,
            maturityLevel = score.maturityLevel,
            createdAt = score.createdAt
        )
    }
}

// ---------------------------------------------------------------------------
// Controller
// ---------------------------------------------------------------------------

@RestController
class AssessmentController(
    private val assessmentRepository: AssessmentRepository,
    private val responseRepository: ResponseRepository,
    private val scoreRepository: ScoreRepository,
    private val scoringService: ScoringService
) {

    // -----------------------------------------------------------------------
    // GET /api/v1/organizations/{orgId}/assessments
    // -----------------------------------------------------------------------
    @GetMapping("/api/v1/organizations/{orgId}/assessments")
    fun listByOrganization(
        @PathVariable orgId: UUID,
        @AuthenticationPrincipal user: UserDetailsImpl
    ): ResponseEntity<List<AssessmentResponse>> {
        user.verifyOrgAccess(orgId)

        val assessments = assessmentRepository.findByOrganizationId(orgId)
        return ResponseEntity.ok(assessments.map { AssessmentResponse.from(it) })
    }

    // -----------------------------------------------------------------------
    // POST /api/v1/organizations/{orgId}/assessments
    // -----------------------------------------------------------------------
    @PostMapping("/api/v1/organizations/{orgId}/assessments")
    fun create(
        @PathVariable orgId: UUID,
        @RequestBody(required = false) request: CreateAssessmentRequest?,
        @AuthenticationPrincipal user: UserDetailsImpl
    ): ResponseEntity<AssessmentResponse> {
        user.verifyOrgAccess(orgId)

        val assessment = assessmentRepository.save(
            Assessment(
                organizationId = orgId,
                title = request?.title,
                status = AssessmentStatus.DRAFT
            )
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(AssessmentResponse.from(assessment))
    }

    // -----------------------------------------------------------------------
    // GET /api/v1/assessments/{id}
    // -----------------------------------------------------------------------
    @GetMapping("/api/v1/assessments/{id}")
    fun getById(
        @PathVariable id: UUID,
        @AuthenticationPrincipal user: UserDetailsImpl
    ): ResponseEntity<AssessmentDetailResponse> {
        val assessment = assessmentRepository.findById(id)
            .orElseThrow { NoSuchElementException("Assessment not found with id: $id") }

        user.verifyOrgAccess(assessment.organizationId)

        val responses = responseRepository.findByAssessmentId(id)
        return ResponseEntity.ok(AssessmentDetailResponse.from(assessment, responses))
    }

    // -----------------------------------------------------------------------
    // POST /api/v1/assessments/{id}/responses
    // -----------------------------------------------------------------------
    @PostMapping("/api/v1/assessments/{id}/responses")
    fun submitResponses(
        @PathVariable id: UUID,
        @Valid @RequestBody requests: List<SubmitResponseRequest>,
        @AuthenticationPrincipal user: UserDetailsImpl
    ): ResponseEntity<List<ResponseDto>> {
        val assessment = assessmentRepository.findById(id)
            .orElseThrow { NoSuchElementException("Assessment not found with id: $id") }

        user.verifyOrgAccess(assessment.organizationId)

        // Assessment must be draft or in_progress
        if (assessment.status != AssessmentStatus.DRAFT && assessment.status != AssessmentStatus.IN_PROGRESS) {
            throw IllegalAssessmentStateException(
                "Responses can only be submitted when assessment is draft or in_progress, but current status is '${assessment.status.toDb()}'"
            )
        }

        val savedResponses = requests.map { req ->
            // UPSERT: update if response exists for this assessment+question, create if not
            val existing = responseRepository.findByAssessmentIdAndQuestionId(id, req.questionId)
            if (existing != null) {
                responseRepository.save(
                    existing.copy(
                        value = req.value,
                        notes = req.notes
                    )
                )
            } else {
                responseRepository.save(
                    Response(
                        assessmentId = id,
                        questionId = req.questionId,
                        value = req.value,
                        notes = req.notes
                    )
                )
            }
        }

        // Transition status to in_progress if currently draft
        if (assessment.status == AssessmentStatus.DRAFT) {
            assessmentRepository.save(
                assessment.copy(
                    status = AssessmentStatus.IN_PROGRESS,
                    updatedAt = Instant.now()
                )
            )
        }

        return ResponseEntity.ok(savedResponses.map { ResponseDto.from(it) })
    }

    // -----------------------------------------------------------------------
    // POST /api/v1/assessments/{id}/complete
    // -----------------------------------------------------------------------
    @PostMapping("/api/v1/assessments/{id}/complete")
    fun complete(
        @PathVariable id: UUID,
        @AuthenticationPrincipal user: UserDetailsImpl
    ): ResponseEntity<AssessmentResponse> {
        val assessment = assessmentRepository.findById(id)
            .orElseThrow { NoSuchElementException("Assessment not found with id: $id") }

        user.verifyOrgAccess(assessment.organizationId)

        val completed = scoringService.completeAssessment(id)
        return ResponseEntity.ok(AssessmentResponse.from(completed))
    }

    // -----------------------------------------------------------------------
    // GET /api/v1/assessments/{id}/scores
    // -----------------------------------------------------------------------
    @GetMapping("/api/v1/assessments/{id}/scores")
    fun getScores(
        @PathVariable id: UUID,
        @AuthenticationPrincipal user: UserDetailsImpl
    ): ResponseEntity<List<ScoreResponse>> {
        val assessment = assessmentRepository.findById(id)
            .orElseThrow { NoSuchElementException("Assessment not found with id: $id") }

        user.verifyOrgAccess(assessment.organizationId)

        val scores = scoreRepository.findByAssessmentId(id)
        return ResponseEntity.ok(scores.map { ScoreResponse.from(it) })
    }

}
