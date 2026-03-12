package com.agentictooling.amm.progress

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class ProgressEntry(
    val assessmentId: UUID,
    val completedAt: Instant,
    val dimensionName: String,
    val dimensionSlug: String,
    val score: BigDecimal,
    val maturityLevel: String,
    val previousScore: BigDecimal?,
    val delta: BigDecimal?
)

@Service
class ProgressService(
    private val jdbcTemplate: NamedParameterJdbcTemplate
) {

    fun getProgress(orgId: UUID, dimensionSlug: String?): List<ProgressEntry> {
        val sql = buildString {
            append(
                """
                SELECT a.id AS assessment_id,
                       a.completed_at,
                       d.name AS dimension_name,
                       d.slug AS dimension_slug,
                       s.score,
                       s.maturity_level,
                       LAG(s.score) OVER (PARTITION BY s.dimension_id ORDER BY a.completed_at) AS previous_score,
                       s.score - LAG(s.score) OVER (PARTITION BY s.dimension_id ORDER BY a.completed_at) AS delta
                FROM scores s
                JOIN assessments a ON a.id = s.assessment_id
                JOIN dimensions d ON d.id = s.dimension_id
                WHERE a.organization_id = :orgId
                  AND a.status = 'completed'
                """.trimIndent()
            )
            if (dimensionSlug != null) {
                append("\n  AND d.slug = :dimensionSlug")
            }
            append("\nORDER BY a.completed_at, d.sort_order")
        }

        val params = MapSqlParameterSource()
            .addValue("orgId", orgId)
        if (dimensionSlug != null) {
            params.addValue("dimensionSlug", dimensionSlug)
        }

        return jdbcTemplate.query(sql, params) { rs, _ ->
            ProgressEntry(
                assessmentId = rs.getObject("assessment_id", UUID::class.java),
                completedAt = rs.getTimestamp("completed_at").toInstant(),
                dimensionName = rs.getString("dimension_name"),
                dimensionSlug = rs.getString("dimension_slug"),
                score = rs.getBigDecimal("score"),
                maturityLevel = rs.getString("maturity_level"),
                previousScore = rs.getBigDecimal("previous_score"),
                delta = rs.getBigDecimal("delta")
            )
        }
    }
}
