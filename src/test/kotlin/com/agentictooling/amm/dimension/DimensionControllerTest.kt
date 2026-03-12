package com.agentictooling.amm.dimension

import com.fasterxml.jackson.databind.ObjectMapper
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
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.math.BigDecimal
import java.util.*

@WebMvcTest(DimensionController::class)
@Import(SecurityConfig::class, RateLimitConfig::class)
class DimensionControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @MockkBean
    private lateinit var dimensionRepository: DimensionRepository

    @MockkBean
    private lateinit var questionRepository: QuestionRepository

    @MockkBean
    private lateinit var jwtService: JwtService

    private val dimId = UUID.randomUUID()
    private val qId = UUID.randomUUID()

    private val testDimension = Dimension(
        id = dimId,
        name = "Tooling",
        slug = "tooling",
        description = "Tool adoption maturity",
        sortOrder = 1
    )

    private val testQuestion = Question(
        id = qId,
        dimensionId = dimId,
        text = "How mature is your tooling?",
        weight = BigDecimal("1.00"),
        choices = """[{"value":1,"label":"Not started"},{"value":2,"label":"Ad hoc"},{"value":3,"label":"Defined"},{"value":4,"label":"Managed"},{"value":5,"label":"Optimizing"}]""",
        sortOrder = 1,
        active = true
    )

    private fun adminUser() = UserDetailsImpl(
        userId = UUID.randomUUID(),
        email = "admin@example.com",
        roles = listOf("ADMIN"),
        orgIds = emptyList()
    )

    private fun regularUser() = UserDetailsImpl(
        userId = UUID.randomUUID(),
        email = "user@example.com",
        roles = listOf("USER"),
        orgIds = emptyList()
    )

    @Nested
    inner class ListDimensions {

        @Test
        fun `list dimensions is publicly accessible without auth`() {
            every { dimensionRepository.findAllByOrderBySortOrder() } returns listOf(testDimension)
            every { questionRepository.findByDimensionId(dimId) } returns listOf(testQuestion)

            mockMvc.get("/api/v1/dimensions")
                .andExpect {
                    status { isOk() }
                    jsonPath("$.length()") { value(1) }
                    jsonPath("$[0].name") { value("Tooling") }
                    jsonPath("$[0].slug") { value("tooling") }
                    jsonPath("$[0].questions.length()") { value(1) }
                }
        }

        @Test
        fun `list dimensions returns empty array when no dimensions`() {
            every { dimensionRepository.findAllByOrderBySortOrder() } returns emptyList()

            mockMvc.get("/api/v1/dimensions")
                .andExpect {
                    status { isOk() }
                    jsonPath("$.length()") { value(0) }
                }
        }
    }

    @Nested
    inner class GetDimension {

        @Test
        fun `get dimension by ID is publicly accessible`() {
            every { dimensionRepository.findById(dimId) } returns Optional.of(testDimension)
            every { questionRepository.findByDimensionId(dimId) } returns listOf(testQuestion)

            mockMvc.get("/api/v1/dimensions/$dimId")
                .andExpect {
                    status { isOk() }
                    jsonPath("$.id") { value(dimId.toString()) }
                    jsonPath("$.name") { value("Tooling") }
                    jsonPath("$.questions.length()") { value(1) }
                    jsonPath("$.questions[0].text") { value("How mature is your tooling?") }
                    jsonPath("$.questions[0].choices.length()") { value(5) }
                    jsonPath("$.questions[0].choices[0].value") { value(1) }
                    jsonPath("$.questions[0].choices[0].label") { value("Not started") }
                }
        }

        @Test
        fun `get non-existent dimension returns 404`() {
            val unknownId = UUID.randomUUID()
            every { dimensionRepository.findById(unknownId) } returns Optional.empty()

            mockMvc.get("/api/v1/dimensions/$unknownId")
                .andExpect {
                    status { isNotFound() }
                }
        }
    }

    @Nested
    inner class CreateDimension {

        @Test
        fun `ADMIN can create dimension returns 201`() {
            val request = CreateDimensionRequest(
                name = "Observability",
                slug = "observability",
                description = "Monitoring and observability maturity",
                sortOrder = 2
            )

            val savedDimension = Dimension(
                id = UUID.randomUUID(),
                name = "Observability",
                slug = "observability",
                description = "Monitoring and observability maturity",
                sortOrder = 2
            )

            every { dimensionRepository.save(any()) } returns savedDimension

            mockMvc.post("/api/v1/dimensions") {
                with(user(adminUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isCreated() }
                jsonPath("$.name") { value("Observability") }
                jsonPath("$.slug") { value("observability") }
                jsonPath("$.questions.length()") { value(0) }
            }
        }

        @Test
        fun `USER cannot create dimension returns 403`() {
            val request = CreateDimensionRequest(
                name = "Observability",
                description = "Test"
            )

            mockMvc.post("/api/v1/dimensions") {
                with(user(regularUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isForbidden() }
            }
        }

        @Test
        fun `unauthenticated user cannot create dimension`() {
            val request = CreateDimensionRequest(
                name = "Observability",
                description = "Test"
            )

            mockMvc.post("/api/v1/dimensions") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isUnauthorized() }
            }
        }

        @Test
        fun `create dimension with blank name returns 400`() {
            val request = mapOf(
                "name" to "",
                "description" to "Test"
            )

            mockMvc.post("/api/v1/dimensions") {
                with(user(adminUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isBadRequest() }
            }
        }
    }
}
