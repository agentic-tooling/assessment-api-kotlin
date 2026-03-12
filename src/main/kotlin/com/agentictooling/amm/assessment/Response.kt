package com.agentictooling.amm.assessment

import org.springframework.data.annotation.Id
import org.springframework.data.jdbc.repository.query.Query
import org.springframework.data.relational.core.mapping.Column
import org.springframework.data.relational.core.mapping.Table
import org.springframework.data.repository.CrudRepository
import java.time.Instant
import java.util.UUID

@Table("responses")
data class Response(
    @Id
    val id: UUID? = null,
    @Column("assessment_id")
    val assessmentId: UUID,
    @Column("question_id")
    val questionId: UUID,
    val value: Int,
    val notes: String? = null,
    @Column("created_at")
    val createdAt: Instant = Instant.now()
)

interface ResponseRepository : CrudRepository<Response, UUID> {
    @Query("SELECT * FROM responses WHERE assessment_id = :assessmentId ORDER BY created_at ASC")
    fun findByAssessmentId(assessmentId: UUID): List<Response>

    @Query("SELECT * FROM responses WHERE assessment_id = :assessmentId AND question_id = :questionId")
    fun findByAssessmentIdAndQuestionId(assessmentId: UUID, questionId: UUID): Response?
}
