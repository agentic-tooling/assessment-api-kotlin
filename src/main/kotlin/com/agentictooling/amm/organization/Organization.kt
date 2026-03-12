package com.agentictooling.amm.organization

import org.springframework.data.annotation.Id
import org.springframework.data.jdbc.repository.query.Query
import org.springframework.data.relational.core.mapping.Column
import org.springframework.data.relational.core.mapping.Table
import org.springframework.data.repository.CrudRepository
import org.springframework.data.repository.PagingAndSortingRepository
import java.time.Instant
import java.util.UUID

@Table("organizations")
data class Organization(
    @Id
    val id: UUID? = null,
    val name: String,
    val slug: String,
    val description: String? = null,
    @Column("created_at")
    val createdAt: Instant = Instant.now(),
    @Column("updated_at")
    val updatedAt: Instant = Instant.now()
)

interface OrganizationRepository : CrudRepository<Organization, UUID>, PagingAndSortingRepository<Organization, UUID> {
    fun findBySlug(slug: String): Organization?

    @Query("SELECT * FROM organizations ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
    fun findAllPaginated(limit: Int, offset: Int): List<Organization>

    @Query("SELECT COUNT(*) FROM organizations")
    fun countAll(): Long

    @Query("SELECT * FROM organizations WHERE id IN (:ids) ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
    fun findByIdIn(ids: List<UUID>, limit: Int, offset: Int): List<Organization>

    @Query("SELECT COUNT(*) FROM organizations WHERE id IN (:ids)")
    fun countByIdIn(ids: List<UUID>): Long
}
