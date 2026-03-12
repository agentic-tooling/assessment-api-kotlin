package com.agentictooling.amm.assessment

import org.springframework.data.annotation.Id
import org.springframework.data.jdbc.repository.query.Query
import org.springframework.data.relational.core.mapping.Column
import org.springframework.data.relational.core.mapping.Table
import org.springframework.data.repository.CrudRepository
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Table("scores")
data class Score(
    @Id
    val id: UUID? = null,
    @Column("assessment_id")
    val assessmentId: UUID,
    @Column("dimension_id")
    val dimensionId: UUID? = null,
    val score: BigDecimal,
    @Column("max_score")
    val maxScore: BigDecimal,
    @Column("maturity_level")
    val maturityLevel: String,
    @Column("created_at")
    val createdAt: Instant = Instant.now()
)

interface ScoreRepository : CrudRepository<Score, UUID> {
    @Query("SELECT * FROM scores WHERE assessment_id = :assessmentId ORDER BY dimension_id ASC NULLS LAST")
    fun findByAssessmentId(assessmentId: UUID): List<Score>

    @Query("SELECT * FROM scores WHERE assessment_id = :assessmentId AND dimension_id IS NULL")
    fun findByAssessmentIdAndDimensionIdIsNull(assessmentId: UUID): Score?
}
