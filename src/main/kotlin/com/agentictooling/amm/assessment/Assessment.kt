package com.agentictooling.amm.assessment

import org.springframework.data.annotation.Id
import org.springframework.data.jdbc.repository.query.Query
import org.springframework.data.relational.core.mapping.Column
import org.springframework.data.relational.core.mapping.Table
import org.springframework.data.repository.CrudRepository
import java.time.Instant
import java.util.UUID

enum class AssessmentStatus {
    DRAFT,
    IN_PROGRESS,
    COMPLETED,
    ARCHIVED;

    fun toDb(): String = name.lowercase()

    companion object {
        fun fromDb(value: String): AssessmentStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) || it.toDb() == value }
                ?: throw IllegalArgumentException("Unknown assessment status: $value")
    }
}

@Table("assessments")
data class Assessment(
    @Id
    val id: UUID? = null,
    @Column("organization_id")
    val organizationId: UUID,
    val title: String? = null,
    val status: AssessmentStatus = AssessmentStatus.DRAFT,
    @Column("completed_at")
    val completedAt: Instant? = null,
    @Column("created_at")
    val createdAt: Instant = Instant.now(),
    @Column("updated_at")
    val updatedAt: Instant = Instant.now()
)

interface AssessmentRepository : CrudRepository<Assessment, UUID> {
    @Query("SELECT * FROM assessments WHERE organization_id = :organizationId ORDER BY created_at DESC")
    fun findByOrganizationId(organizationId: UUID): List<Assessment>
}
