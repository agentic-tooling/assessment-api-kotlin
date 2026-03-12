package com.agentictooling.amm.organization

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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.time.Instant
import java.util.*

@WebMvcTest(OrganizationController::class)
@Import(SecurityConfig::class, RateLimitConfig::class)
class OrganizationControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @MockkBean
    private lateinit var organizationRepository: OrganizationRepository

    @MockkBean
    private lateinit var jwtService: JwtService

    private val orgId = UUID.randomUUID()
    private val orgId2 = UUID.randomUUID()

    private val testOrg = Organization(
        id = orgId,
        name = "Test Org",
        slug = "test-org",
        description = "A test organization",
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T00:00:00Z")
    )

    private val testOrg2 = Organization(
        id = orgId2,
        name = "Other Org",
        slug = "other-org",
        description = "Another organization",
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T00:00:00Z")
    )

    private fun adminUser() = UserDetailsImpl(
        userId = UUID.randomUUID(),
        email = "admin@example.com",
        roles = listOf("ADMIN"),
        orgIds = emptyList()
    )

    private fun regularUser(vararg orgIds: UUID) = UserDetailsImpl(
        userId = UUID.randomUUID(),
        email = "user@example.com",
        roles = listOf("USER"),
        orgIds = orgIds.toList()
    )

    @Nested
    inner class CreateOrg {

        @Test
        fun `ADMIN can create organization returns 201`() {
            val request = CreateOrganizationRequest(
                name = "New Org",
                description = "Description"
            )

            every { organizationRepository.save(any()) } returns testOrg

            mockMvc.post("/api/v1/organizations") {
                with(user(adminUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isCreated() }
                jsonPath("$.name") { value("Test Org") }
                jsonPath("$.slug") { value("test-org") }
            }
        }

        @Test
        fun `USER cannot create organization returns 403`() {
            val request = CreateOrganizationRequest(
                name = "New Org",
                description = "Description"
            )

            mockMvc.post("/api/v1/organizations") {
                with(user(regularUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isForbidden() }
            }
        }

        @Test
        fun `unauthenticated user cannot create organization`() {
            val request = CreateOrganizationRequest(
                name = "New Org",
                description = "Description"
            )

            mockMvc.post("/api/v1/organizations") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isUnauthorized() }
            }
        }
    }

    @Nested
    inner class ListOrgs {

        @Test
        fun `ADMIN sees all organizations paginated`() {
            every { organizationRepository.countAll() } returns 2L
            every { organizationRepository.findAllPaginated(20, 0) } returns listOf(testOrg, testOrg2)

            mockMvc.get("/api/v1/organizations") {
                with(user(adminUser()))
            }.andExpect {
                status { isOk() }
                jsonPath("$.content.length()") { value(2) }
                jsonPath("$.totalElements") { value(2) }
                jsonPath("$.page") { value(0) }
                jsonPath("$.size") { value(20) }
            }
        }

        @Test
        fun `USER only sees their organizations`() {
            // User belongs to orgId but not orgId2
            every { organizationRepository.countByIdIn(listOf(orgId)) } returns 1L
            every { organizationRepository.findByIdIn(listOf(orgId), 20, 0) } returns listOf(testOrg)

            mockMvc.get("/api/v1/organizations") {
                with(user(regularUser(orgId)))
            }.andExpect {
                status { isOk() }
                jsonPath("$.content.length()") { value(1) }
                jsonPath("$.content[0].id") { value(orgId.toString()) }
                jsonPath("$.totalElements") { value(1) }
                jsonPath("$.totalPages") { value(1) }
            }
        }

        @Test
        fun `USER with multiple orgs gets correct pagination metadata`() {
            val orgId3 = UUID.randomUUID()
            val testOrg3 = Organization(
                id = orgId3,
                name = "Third Org",
                slug = "third-org",
                description = "A third organization",
                createdAt = Instant.parse("2026-01-01T00:00:00Z"),
                updatedAt = Instant.parse("2026-01-01T00:00:00Z")
            )
            val userOrgIds = listOf(orgId, orgId2, orgId3)

            every { organizationRepository.countByIdIn(userOrgIds) } returns 3L
            every { organizationRepository.findByIdIn(userOrgIds, 2, 0) } returns listOf(testOrg, testOrg2)

            mockMvc.get("/api/v1/organizations") {
                with(user(regularUser(orgId, orgId2, orgId3)))
                param("size", "2")
            }.andExpect {
                status { isOk() }
                jsonPath("$.content.length()") { value(2) }
                jsonPath("$.totalElements") { value(3) }
                jsonPath("$.totalPages") { value(2) }
                jsonPath("$.page") { value(0) }
                jsonPath("$.size") { value(2) }
            }
        }

        @Test
        fun `USER with multiple orgs can request second page`() {
            val orgId3 = UUID.randomUUID()
            val testOrg3 = Organization(
                id = orgId3,
                name = "Third Org",
                slug = "third-org",
                description = "A third organization",
                createdAt = Instant.parse("2026-01-01T00:00:00Z"),
                updatedAt = Instant.parse("2026-01-01T00:00:00Z")
            )
            val userOrgIds = listOf(orgId, orgId2, orgId3)

            every { organizationRepository.countByIdIn(userOrgIds) } returns 3L
            every { organizationRepository.findByIdIn(userOrgIds, 2, 2) } returns listOf(testOrg3)

            mockMvc.get("/api/v1/organizations") {
                with(user(regularUser(orgId, orgId2, orgId3)))
                param("page", "1")
                param("size", "2")
            }.andExpect {
                status { isOk() }
                jsonPath("$.content.length()") { value(1) }
                jsonPath("$.content[0].id") { value(orgId3.toString()) }
                jsonPath("$.totalElements") { value(3) }
                jsonPath("$.totalPages") { value(2) }
                jsonPath("$.page") { value(1) }
            }
        }

        @Test
        fun `USER with no orgs sees empty results`() {
            mockMvc.get("/api/v1/organizations") {
                with(user(regularUser()))
            }.andExpect {
                status { isOk() }
                jsonPath("$.content.length()") { value(0) }
                jsonPath("$.totalElements") { value(0) }
                jsonPath("$.totalPages") { value(0) }
            }
        }

        @Test
        fun `pagination parameters are respected`() {
            every { organizationRepository.countAll() } returns 50L
            every { organizationRepository.findAllPaginated(10, 20) } returns listOf(testOrg)

            mockMvc.get("/api/v1/organizations") {
                with(user(adminUser()))
                param("page", "2")
                param("size", "10")
            }.andExpect {
                status { isOk() }
                jsonPath("$.page") { value(2) }
                jsonPath("$.size") { value(10) }
            }
        }
    }

    @Nested
    inner class GetOrgById {

        @Test
        fun `ADMIN can get any organization`() {
            every { organizationRepository.findById(orgId) } returns Optional.of(testOrg)

            mockMvc.get("/api/v1/organizations/$orgId") {
                with(user(adminUser()))
            }.andExpect {
                status { isOk() }
                jsonPath("$.id") { value(orgId.toString()) }
                jsonPath("$.name") { value("Test Org") }
            }
        }

        @Test
        fun `USER can access their own organization`() {
            every { organizationRepository.findById(orgId) } returns Optional.of(testOrg)

            mockMvc.get("/api/v1/organizations/$orgId") {
                with(user(regularUser(orgId)))
            }.andExpect {
                status { isOk() }
                jsonPath("$.id") { value(orgId.toString()) }
            }
        }

        @Test
        fun `USER cannot access organization they do not belong to`() {
            every { organizationRepository.findById(orgId) } returns Optional.of(testOrg)

            mockMvc.get("/api/v1/organizations/$orgId") {
                with(user(regularUser(orgId2)))
            }.andExpect {
                status { isNotFound() }
            }
        }

        @Test
        fun `non-existent organization returns 404`() {
            val unknownId = UUID.randomUUID()
            every { organizationRepository.findById(unknownId) } returns Optional.empty()

            mockMvc.get("/api/v1/organizations/$unknownId") {
                with(user(adminUser()))
            }.andExpect {
                status { isNotFound() }
            }
        }
    }

    @Nested
    inner class UpdateOrg {

        @Test
        fun `ADMIN can update organization`() {
            val request = UpdateOrganizationRequest(
                name = "Updated Org",
                slug = "updated-org",
                description = "Updated description"
            )
            val updatedOrg = testOrg.copy(name = "Updated Org", slug = "updated-org")

            every { organizationRepository.findById(orgId) } returns Optional.of(testOrg)
            every { organizationRepository.save(any()) } returns updatedOrg

            mockMvc.put("/api/v1/organizations/$orgId") {
                with(user(adminUser()))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isOk() }
                jsonPath("$.name") { value("Updated Org") }
            }
        }

        @Test
        fun `USER cannot update organization returns 403`() {
            val request = UpdateOrganizationRequest(name = "Hacked")

            mockMvc.put("/api/v1/organizations/$orgId") {
                with(user(regularUser(orgId)))
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isForbidden() }
            }
        }
    }

    @Nested
    inner class DeleteOrg {

        @Test
        fun `ADMIN can delete organization returns 204`() {
            every { organizationRepository.existsById(orgId) } returns true
            every { organizationRepository.deleteById(orgId) } returns Unit

            mockMvc.delete("/api/v1/organizations/$orgId") {
                with(user(adminUser()))
            }.andExpect {
                status { isNoContent() }
            }
        }

        @Test
        fun `USER cannot delete organization returns 403`() {
            mockMvc.delete("/api/v1/organizations/$orgId") {
                with(user(regularUser(orgId)))
            }.andExpect {
                status { isForbidden() }
            }
        }

        @Test
        fun `delete non-existent organization returns 404`() {
            val unknownId = UUID.randomUUID()
            every { organizationRepository.existsById(unknownId) } returns false

            mockMvc.delete("/api/v1/organizations/$unknownId") {
                with(user(adminUser()))
            }.andExpect {
                status { isNotFound() }
            }
        }
    }
}
