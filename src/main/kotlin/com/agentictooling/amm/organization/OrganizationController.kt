package com.agentictooling.amm.organization

import com.agentictooling.amm.auth.UserDetailsImpl
import com.agentictooling.amm.common.toSlug
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import java.time.Instant
import java.util.UUID

// ---------------------------------------------------------------------------
// DTOs
// ---------------------------------------------------------------------------

data class CreateOrganizationRequest(
    @field:NotBlank(message = "Name is required")
    @field:Size(max = 255, message = "Name must be at most 255 characters")
    val name: String,

    @field:Size(max = 100, message = "Slug must be at most 100 characters")
    val slug: String? = null,

    val description: String? = null
)

data class UpdateOrganizationRequest(
    @field:NotBlank(message = "Name is required")
    @field:Size(max = 255, message = "Name must be at most 255 characters")
    val name: String,

    @field:Size(max = 100, message = "Slug must be at most 100 characters")
    val slug: String? = null,

    val description: String? = null
)

data class OrganizationResponse(
    val id: UUID,
    val name: String,
    val slug: String,
    val description: String?,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    companion object {
        fun from(org: Organization) = OrganizationResponse(
            id = requireNotNull(org.id) { "Organization ID must not be null" },
            name = org.name,
            slug = org.slug,
            description = org.description,
            createdAt = org.createdAt,
            updatedAt = org.updatedAt
        )
    }
}

data class PaginatedResponse<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int
)

// ---------------------------------------------------------------------------
// Controller
// ---------------------------------------------------------------------------

@RestController
@RequestMapping("/api/v1/organizations")
class OrganizationController(
    private val organizationRepository: OrganizationRepository
) {

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    fun create(@Valid @RequestBody request: CreateOrganizationRequest): ResponseEntity<OrganizationResponse> {
        val slug = request.slug?.ifBlank { null } ?: request.name.toSlug()
        val org = organizationRepository.save(
            Organization(
                name = request.name,
                slug = slug,
                description = request.description
            )
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(OrganizationResponse.from(org))
    }

    @GetMapping
    fun list(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @AuthenticationPrincipal user: UserDetailsImpl
    ): ResponseEntity<PaginatedResponse<OrganizationResponse>> {
        val effectiveSize = size.coerceIn(1, 100)
        val offset = page * effectiveSize

        val isAdmin = user.roles.contains("ADMIN")

        val total: Long
        val orgs: List<Organization>

        if (isAdmin) {
            total = organizationRepository.countAll()
            orgs = organizationRepository.findAllPaginated(effectiveSize, offset)
        } else {
            if (user.orgIds.isEmpty()) {
                total = 0L
                orgs = emptyList()
            } else {
                total = organizationRepository.countByIdIn(user.orgIds)
                orgs = organizationRepository.findByIdIn(user.orgIds, effectiveSize, offset)
            }
        }

        val totalPages = if (total == 0L) 0 else ((total + effectiveSize - 1) / effectiveSize).toInt()

        val response = PaginatedResponse(
            content = orgs.map { OrganizationResponse.from(it) },
            page = page,
            size = effectiveSize,
            totalElements = total,
            totalPages = totalPages
        )
        return ResponseEntity.ok(response)
    }

    @GetMapping("/{id}")
    fun getById(
        @PathVariable id: UUID,
        @AuthenticationPrincipal user: UserDetailsImpl
    ): ResponseEntity<OrganizationResponse> {
        val org = organizationRepository.findById(id)
            .orElseThrow { NoSuchElementException("Organization not found with id: $id") }

        // Non-admin users can only access their own organizations
        if (!user.roles.contains("ADMIN") && org.id !in user.orgIds) {
            throw NoSuchElementException("Organization not found with id: $id")
        }

        return ResponseEntity.ok(OrganizationResponse.from(org))
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    fun update(
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateOrganizationRequest
    ): ResponseEntity<OrganizationResponse> {
        val existing = organizationRepository.findById(id)
            .orElseThrow { NoSuchElementException("Organization not found with id: $id") }

        val slug = request.slug?.ifBlank { null } ?: request.name.toSlug()
        val updated = organizationRepository.save(
            existing.copy(
                name = request.name,
                slug = slug,
                description = request.description,
                updatedAt = Instant.now()
            )
        )
        return ResponseEntity.ok(OrganizationResponse.from(updated))
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    fun delete(@PathVariable id: UUID): ResponseEntity<Void> {
        if (!organizationRepository.existsById(id)) {
            throw NoSuchElementException("Organization not found with id: $id")
        }
        organizationRepository.deleteById(id)
        return ResponseEntity.noContent().build()
    }

}
