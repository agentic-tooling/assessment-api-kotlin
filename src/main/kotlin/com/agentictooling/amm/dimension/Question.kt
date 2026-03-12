package com.agentictooling.amm.dimension

import org.springframework.data.annotation.Id
import org.springframework.data.jdbc.repository.query.Query
import org.springframework.data.relational.core.mapping.Column
import org.springframework.data.relational.core.mapping.Table
import org.springframework.data.repository.CrudRepository
import java.math.BigDecimal
import java.util.UUID

@Table("questions")
data class Question(
    @Id
    val id: UUID? = null,
    @Column("dimension_id")
    val dimensionId: UUID,
    val text: String,
    val weight: BigDecimal = BigDecimal("1.00"),
    val choices: String,
    @Column("sort_order")
    val sortOrder: Int = 0,
    val active: Boolean = true
)

interface QuestionRepository : CrudRepository<Question, UUID> {
    @Query("SELECT * FROM questions WHERE dimension_id = :dimensionId ORDER BY sort_order ASC")
    fun findByDimensionId(dimensionId: UUID): List<Question>

    @Query("SELECT * FROM questions WHERE dimension_id = :dimensionId AND active = true ORDER BY sort_order ASC")
    fun findByDimensionIdAndActiveTrue(dimensionId: UUID): List<Question>
}
