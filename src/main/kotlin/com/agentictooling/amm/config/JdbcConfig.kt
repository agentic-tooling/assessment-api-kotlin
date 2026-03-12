package com.agentictooling.amm.config

import com.agentictooling.amm.assessment.AssessmentStatus
import org.springframework.context.annotation.Configuration
import org.springframework.core.convert.converter.Converter
import org.springframework.data.convert.ReadingConverter
import org.springframework.data.convert.WritingConverter
import org.springframework.data.jdbc.core.convert.JdbcCustomConversions
import org.springframework.data.jdbc.repository.config.AbstractJdbcConfiguration
import java.sql.Array
import java.sql.JDBCType

/**
 * Registers custom converters so that Spring Data JDBC can map
 * PostgreSQL VARCHAR[] columns to List<String> and back.
 */
@Configuration
class JdbcConfig : AbstractJdbcConfiguration() {

    override fun jdbcCustomConversions(): JdbcCustomConversions {
        return JdbcCustomConversions(
            listOf(
                SqlArrayToStringListConverter(),
                StringListToSqlArrayConverter(),
                AssessmentStatusReadConverter(),
                AssessmentStatusWriteConverter()
            )
        )
    }

    /**
     * Reads a java.sql.Array (from PostgreSQL VARCHAR[]) into a List<String>.
     */
    @ReadingConverter
    class SqlArrayToStringListConverter : Converter<Array, List<String>> {
        override fun convert(source: Array): List<String> {
            val javaArray = source.array
            @Suppress("UNCHECKED_CAST")
            return when (javaArray) {
                is kotlin.Array<*> -> javaArray.filterIsInstance<String>()
                else -> emptyList()
            }
        }
    }

    /**
     * Writes a List<String> as a JdbcValue wrapping a String array,
     * which Spring Data JDBC sends to PostgreSQL as VARCHAR[].
     */
    @WritingConverter
    class StringListToSqlArrayConverter : Converter<List<String>, org.springframework.data.jdbc.core.convert.JdbcValue> {
        override fun convert(source: List<String>): org.springframework.data.jdbc.core.convert.JdbcValue {
            return org.springframework.data.jdbc.core.convert.JdbcValue.of(
                source.toTypedArray(),
                JDBCType.VARCHAR
            )
        }
    }

    /**
     * Reads a VARCHAR status column into an AssessmentStatus enum.
     */
    @ReadingConverter
    class AssessmentStatusReadConverter : Converter<String, AssessmentStatus> {
        override fun convert(source: String): AssessmentStatus =
            AssessmentStatus.fromDb(source)
    }

    /**
     * Writes an AssessmentStatus enum to a VARCHAR status column.
     */
    @WritingConverter
    class AssessmentStatusWriteConverter : Converter<AssessmentStatus, String> {
        override fun convert(source: AssessmentStatus): String =
            source.toDb()
    }
}
