package com.agentictooling.amm.dimension

import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import java.math.BigDecimal
import java.util.UUID

// ---------------------------------------------------------------------------
// DTOs
// ---------------------------------------------------------------------------

data class CreateQuestionRequest(
    @field:NotBlank(message = "Text is required")
    val text: String,

    val weight: BigDecimal = BigDecimal("1.00"),

    @field:NotEmpty(message = "Choices are required")
    val choices: List<ChoiceDto>,

    val sortOrder: Int = 0,

    val active: Boolean = true
)

data class UpdateQuestionRequest(
    @field:NotBlank(message = "Text is required")
    val text: String,

    val weight: BigDecimal = BigDecimal("1.00"),

    @field:NotEmpty(message = "Choices are required")
    val choices: List<ChoiceDto>,

    val sortOrder: Int = 0,

    val active: Boolean = true
)

// ---------------------------------------------------------------------------
// Controller
// ---------------------------------------------------------------------------

@RestController
class QuestionController(
    private val questionRepository: QuestionRepository,
    private val dimensionRepository: DimensionRepository,
    private val objectMapper: ObjectMapper
) {

    @PostMapping("/api/v1/dimensions/{dimensionId}/questions")
    @PreAuthorize("hasRole('ADMIN')")
    fun create(
        @PathVariable dimensionId: UUID,
        @Valid @RequestBody request: CreateQuestionRequest
    ): ResponseEntity<QuestionResponse> {
        // Verify the dimension exists
        if (!dimensionRepository.existsById(dimensionId)) {
            throw NoSuchElementException("Dimension not found with id: $dimensionId")
        }

        val question = questionRepository.save(
            Question(
                dimensionId = dimensionId,
                text = request.text,
                weight = request.weight,
                choices = serializeChoices(objectMapper, request.choices),
                sortOrder = request.sortOrder,
                active = request.active
            )
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(toQuestionResponse(objectMapper, question))
    }

    @PutMapping("/api/v1/questions/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    fun update(
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateQuestionRequest
    ): ResponseEntity<QuestionResponse> {
        val existing = questionRepository.findById(id)
            .orElseThrow { NoSuchElementException("Question not found with id: $id") }

        val updated = questionRepository.save(
            existing.copy(
                text = request.text,
                weight = request.weight,
                choices = serializeChoices(objectMapper, request.choices),
                sortOrder = request.sortOrder,
                active = request.active
            )
        )
        return ResponseEntity.ok(toQuestionResponse(objectMapper, updated))
    }
}
