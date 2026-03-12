package com.agentictooling.amm.dimension

import org.springframework.data.annotation.Id
import org.springframework.data.jdbc.repository.query.Query
import org.springframework.data.relational.core.mapping.Column
import org.springframework.data.relational.core.mapping.Table
import org.springframework.data.repository.CrudRepository
import java.util.UUID

@Table("dimensions")
data class Dimension(
    @Id
    val id: UUID? = null,
    val name: String,
    val slug: String,
    val description: String? = null,
    @Column("sort_order")
    val sortOrder: Int = 0
)

interface DimensionRepository : CrudRepository<Dimension, UUID> {
    fun findBySlug(slug: String): Dimension?

    @Query("SELECT * FROM dimensions ORDER BY sort_order ASC")
    fun findAllByOrderBySortOrder(): List<Dimension>
}
