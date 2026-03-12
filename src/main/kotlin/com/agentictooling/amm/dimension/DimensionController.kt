package com.agentictooling.amm.dimension

import com.agentictooling.amm.common.toSlug
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import java.math.BigDecimal
import java.util.UUID

// ---------------------------------------------------------------------------
// DTOs
// ---------------------------------------------------------------------------

data class CreateDimensionRequest(
    @field:NotBlank(message = "Name is required")
    @field:Size(max = 255, message = "Name must be at most 255 characters")
    val name: String,

    @field:Size(max = 100, message = "Slug must be at most 100 characters")
    val slug: String? = null,

    val description: String? = null,

    val sortOrder: Int = 0
)

data class UpdateDimensionRequest(
    @field:NotBlank(message = "Name is required")
    @field:Size(max = 255, message = "Name must be at most 255 characters")
    val name: String,

    @field:Size(max = 100, message = "Slug must be at most 100 characters")
    val slug: String? = null,

    val description: String? = null,

    val sortOrder: Int = 0
)

data class ChoiceDto(
    val value: Int,
    val label: String
)

data class QuestionResponse(
    val id: UUID,
    val dimensionId: UUID,
    val text: String,
    val weight: BigDecimal,
    val choices: List<ChoiceDto>,
    val sortOrder: Int,
    val active: Boolean
)

data class DimensionResponse(
    val id: UUID,
    val name: String,
    val slug: String,
    val description: String?,
    val sortOrder: Int,
    val questions: List<QuestionResponse>
)

// ---------------------------------------------------------------------------
// Controller
// ---------------------------------------------------------------------------

@RestController
@RequestMapping("/api/v1/dimensions")
class DimensionController(
    private val dimensionRepository: DimensionRepository,
    private val questionRepository: QuestionRepository,
    private val objectMapper: ObjectMapper
) {

    @GetMapping
    fun listAll(): ResponseEntity<List<DimensionResponse>> {
        val dimensions = dimensionRepository.findAllByOrderBySortOrder()
        val responses = dimensions.map { dimension ->
            val dimId = requireNotNull(dimension.id) { "Dimension ID must not be null" }
            val questions = questionRepository.findByDimensionId(dimId)
            toDimensionResponse(dimension, questions)
        }
        return ResponseEntity.ok(responses)
    }

    @GetMapping("/{id}")
    fun getById(@PathVariable id: UUID): ResponseEntity<DimensionResponse> {
        val dimension = dimensionRepository.findById(id)
            .orElseThrow { NoSuchElementException("Dimension not found with id: $id") }
        val dimId = requireNotNull(dimension.id) { "Dimension ID must not be null" }
        val questions = questionRepository.findByDimensionId(dimId)
        return ResponseEntity.ok(toDimensionResponse(dimension, questions))
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    fun create(@Valid @RequestBody request: CreateDimensionRequest): ResponseEntity<DimensionResponse> {
        val slug = request.slug?.ifBlank { null } ?: request.name.toSlug()
        val dimension = dimensionRepository.save(
            Dimension(
                name = request.name,
                slug = slug,
                description = request.description,
                sortOrder = request.sortOrder
            )
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(toDimensionResponse(dimension, emptyList()))
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    fun update(
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateDimensionRequest
    ): ResponseEntity<DimensionResponse> {
        val existing = dimensionRepository.findById(id)
            .orElseThrow { NoSuchElementException("Dimension not found with id: $id") }

        val slug = request.slug?.ifBlank { null } ?: request.name.toSlug()
        val updated = dimensionRepository.save(
            existing.copy(
                name = request.name,
                slug = slug,
                description = request.description,
                sortOrder = request.sortOrder
            )
        )
        val questions = questionRepository.findByDimensionId(requireNotNull(updated.id) { "Dimension ID must not be null" })
        return ResponseEntity.ok(toDimensionResponse(updated, questions))
    }

    private fun toDimensionResponse(dimension: Dimension, questions: List<Question>): DimensionResponse =
        DimensionResponse(
            id = requireNotNull(dimension.id) { "Dimension ID must not be null" },
            name = dimension.name,
            slug = dimension.slug,
            description = dimension.description,
            sortOrder = dimension.sortOrder,
            questions = questions.map { toQuestionResponse(objectMapper, it) }
        )
}

/**
 * Parses the JSON choices string from a Question entity into a list of ChoiceDto
 * using Jackson ObjectMapper.
 */
internal fun parseChoices(objectMapper: ObjectMapper, json: String): List<ChoiceDto> {
    if (json.isBlank()) return emptyList()
    return objectMapper.readValue(json)
}

/**
 * Serializes a list of ChoiceDto into a JSON array string for storage
 * using Jackson ObjectMapper.
 */
internal fun serializeChoices(objectMapper: ObjectMapper, choices: List<ChoiceDto>): String {
    return objectMapper.writeValueAsString(choices)
}

internal fun toQuestionResponse(objectMapper: ObjectMapper, question: Question): QuestionResponse =
    QuestionResponse(
        id = requireNotNull(question.id) { "Question ID must not be null" },
        dimensionId = question.dimensionId,
        text = question.text,
        weight = question.weight,
        choices = parseChoices(objectMapper, question.choices),
        sortOrder = question.sortOrder,
        active = question.active
    )
