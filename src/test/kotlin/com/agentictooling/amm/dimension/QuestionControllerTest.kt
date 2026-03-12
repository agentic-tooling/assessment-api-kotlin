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
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.math.BigDecimal
import java.util.*

@WebMvcTest(QuestionController::class)
@Import(SecurityConfig::class, RateLimitConfig::class)
class QuestionControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @MockkBean
    private lateinit var questionRepository: QuestionRepository

    @MockkBean
    private lateinit var dimensionRepository: DimensionRepository

    @MockkBean
    private lateinit var jwtService: JwtService

    private val dimId = UUID.randomUUID()
    private val questionId = UUID.randomUUID()

    private val testQuestion = Question(
        id = questionId,
        dimensionId = dimId,
        text = "How mature is your tooling?",
        weight = BigDecimal("1.50"),
        choices = """[{"value":1,"label":"Not started"},{"value":2,"label":"Ad hoc"}]""",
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
    inner class CreateQuestion {

        @Test
        fun `ADMIN can create question returns 201`() {
            val request = CreateQuestionRequest(
                text = "New question",
                weight = BigDecimal("1.50"),
                choices = listOf(
                    ChoiceDto(1, "Not started"),
                    ChoiceDto(2, "Ad hoc")
                ),
                sortOrder = 1,
                active = true
            )

            every { dimensionRepository.existsById(dimId) } returns true
            every { questionRepository.save(any()) } returns testQuestion

            mockMvc.post("/api/v1/dimensions/$dimId/questions") {
                with(user(adminUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isCreated() }
                jsonPath("$.text") { value("How mature is your tooling?") }
                jsonPath("$.weight") { value(1.5) }
                jsonPath("$.choices.length()") { value(2) }
            }
        }

        @Test
        fun `USER cannot create question returns 403`() {
            val request = CreateQuestionRequest(
                text = "Test",
                choices = listOf(ChoiceDto(1, "A"))
            )

            mockMvc.post("/api/v1/dimensions/$dimId/questions") {
                with(user(regularUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isForbidden() }
            }
        }

        @Test
        fun `create question for non-existent dimension returns 404`() {
            val unknownDimId = UUID.randomUUID()
            val request = CreateQuestionRequest(
                text = "Test",
                choices = listOf(ChoiceDto(1, "A"))
            )

            every { dimensionRepository.existsById(unknownDimId) } returns false

            mockMvc.post("/api/v1/dimensions/$unknownDimId/questions") {
                with(user(adminUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isNotFound() }
            }
        }

        @Test
        fun `create question with blank text returns 400`() {
            val request = mapOf(
                "text" to "",
                "choices" to listOf(mapOf("value" to 1, "label" to "A"))
            )

            mockMvc.post("/api/v1/dimensions/$dimId/questions") {
                with(user(adminUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isBadRequest() }
            }
        }
    }

    @Nested
    inner class UpdateQuestion {

        @Test
        fun `ADMIN can update question`() {
            val request = UpdateQuestionRequest(
                text = "Updated question",
                weight = BigDecimal("2.00"),
                choices = listOf(
                    ChoiceDto(1, "Not started"),
                    ChoiceDto(2, "In progress"),
                    ChoiceDto(3, "Done")
                ),
                sortOrder = 2,
                active = true
            )

            val updatedQuestion = testQuestion.copy(
                text = "Updated question",
                weight = BigDecimal("2.00")
            )

            every { questionRepository.findById(questionId) } returns Optional.of(testQuestion)
            every { questionRepository.save(any()) } returns updatedQuestion

            mockMvc.put("/api/v1/questions/$questionId") {
                with(user(adminUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isOk() }
                jsonPath("$.text") { value("Updated question") }
            }
        }

        @Test
        fun `USER cannot update question returns 403`() {
            val request = UpdateQuestionRequest(
                text = "Hacked",
                choices = listOf(ChoiceDto(1, "A"))
            )

            mockMvc.put("/api/v1/questions/$questionId") {
                with(user(regularUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isForbidden() }
            }
        }

        @Test
        fun `update non-existent question returns 404`() {
            val unknownId = UUID.randomUUID()
            val request = UpdateQuestionRequest(
                text = "Test",
                choices = listOf(ChoiceDto(1, "A"))
            )

            every { questionRepository.findById(unknownId) } returns Optional.empty()

            mockMvc.put("/api/v1/questions/$unknownId") {
                with(user(adminUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isNotFound() }
            }
        }
    }
}
