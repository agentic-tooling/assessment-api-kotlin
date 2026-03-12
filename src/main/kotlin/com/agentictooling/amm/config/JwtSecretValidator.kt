package com.agentictooling.amm.config

import jakarta.annotation.PostConstruct
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment

@Configuration
class JwtSecretValidator(
    private val environment: Environment,
    @Value("\${app.jwt.secret:}") private val jwtSecret: String
) {

    companion object {
        private const val MIN_SECRET_LENGTH = 32
    }

    @PostConstruct
    fun validateJwtSecret() {
        val activeProfiles = environment.activeProfiles.toSet()
        if ("test" in activeProfiles) {
            return
        }

        require(jwtSecret.isNotBlank()) {
            "JWT secret must be set via the JWT_SECRET environment variable. " +
                "The application cannot start without a configured secret."
        }

        require(jwtSecret.length >= MIN_SECRET_LENGTH) {
            "JWT secret must be at least $MIN_SECRET_LENGTH characters for HMAC-SHA256. " +
                "Current length: ${jwtSecret.length}."
        }
    }
}
