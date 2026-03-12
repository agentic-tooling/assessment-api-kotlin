package com.agentictooling.amm.config

import com.agentictooling.amm.assessment.AssessmentStatus
import org.springframework.context.annotation.Configuration
import org.springframework.core.convert.converter.Converter
import org.springframework.data.convert.ReadingConverter
import org.springframework.data.convert.WritingConverter
import org.springframework.data.jdbc.core.convert.JdbcCustomConversions
import org.springframework.data.jdbc.repository.config.AbstractJdbcConfiguration
import java.sql.Array

@Configuration
class JdbcConfig : AbstractJdbcConfiguration() {

    override fun jdbcCustomConversions(): JdbcCustomConversions {
        return JdbcCustomConversions(
            listOf(
                SqlArrayToStringListConverter(),
                StringListToStringArrayConverter(),
                AssessmentStatusReadConverter(),
                AssessmentStatusWriteConverter(),
                PGobjectToStringConverter()
            )
        )
    }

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

    @WritingConverter
    class StringListToStringArrayConverter : Converter<List<String>, kotlin.Array<String>> {
        override fun convert(source: List<String>): kotlin.Array<String> {
            return source.toTypedArray()
        }
    }

    @ReadingConverter
    class AssessmentStatusReadConverter : Converter<String, AssessmentStatus> {
        override fun convert(source: String): AssessmentStatus =
            AssessmentStatus.fromDb(source)
    }

    @WritingConverter
    class AssessmentStatusWriteConverter : Converter<AssessmentStatus, String> {
        override fun convert(source: AssessmentStatus): String =
            source.toDb()
    }

    @ReadingConverter
    class PGobjectToStringConverter : Converter<org.postgresql.util.PGobject, String> {
        override fun convert(source: org.postgresql.util.PGobject): String =
            source.value ?: ""
    }
}
