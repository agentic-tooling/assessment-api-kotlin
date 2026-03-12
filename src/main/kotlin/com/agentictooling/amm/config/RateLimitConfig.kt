package com.agentictooling.amm.config

import com.agentictooling.amm.auth.UserDetailsImpl
import com.agentictooling.amm.common.ApiError
import com.fasterxml.jackson.databind.ObjectMapper
import com.github.benmanes.caffeine.cache.Caffeine
import io.github.bucket4j.Bandwidth
import io.github.bucket4j.Bucket
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter
import java.time.Duration
import java.time.Instant

@Configuration
class RateLimitConfig {

    @Bean
    fun rateLimitFilter(
        @Value("\${app.rate-limit.authenticated:100}") authenticatedLimit: Long,
        @Value("\${app.rate-limit.public:20}") publicLimit: Long,
        objectMapper: ObjectMapper
    ): RateLimitFilter {
        return RateLimitFilter(authenticatedLimit, publicLimit, objectMapper)
    }
}

class RateLimitFilter(
    private val authenticatedLimit: Long,
    private val publicLimit: Long,
    private val objectMapper: ObjectMapper
) : OncePerRequestFilter() {

    companion object {
        private const val COMPLETION_LIMIT = 5L
        private val WINDOW = Duration.ofMinutes(1)
        private val COMPLETION_ENDPOINT_PATTERN = Regex(".*/assessments/[^/]+/complete$")
    }

    private val buckets = Caffeine.newBuilder()
        .expireAfterAccess(Duration.ofMinutes(5))
        .maximumSize(100_000)
        .build<String, Bucket>()

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val bucket = resolveBucket(request)
        val probe = bucket.tryConsumeAndReturnRemaining(1)

        if (probe.isConsumed) {
            response.setHeader("X-Rate-Limit-Remaining", probe.remainingTokens.toString())
            response.setHeader(
                "X-Rate-Limit-Reset",
                Instant.now().plusNanos(probe.nanosToWaitForRefill).epochSecond.toString()
            )
            filterChain.doFilter(request, response)
        } else {
            val resetEpoch = Instant.now().plusNanos(probe.nanosToWaitForRefill).epochSecond
            response.setHeader("X-Rate-Limit-Remaining", "0")
            response.setHeader("X-Rate-Limit-Reset", resetEpoch.toString())
            response.status = HttpStatus.TOO_MANY_REQUESTS.value()
            response.contentType = MediaType.APPLICATION_JSON_VALUE

            val error = ApiError(
                status = HttpStatus.TOO_MANY_REQUESTS.value(),
                error = HttpStatus.TOO_MANY_REQUESTS.reasonPhrase,
                message = "Rate limit exceeded. Try again later.",
                path = request.requestURI
            )
            response.writer.write(objectMapper.writeValueAsString(error))
        }
    }

    private fun resolveBucket(request: HttpServletRequest): Bucket {
        val key = resolveKey(request)
        return buckets.get(key) { createBucket(request) }
    }

    private fun resolveKey(request: HttpServletRequest): String {
        val auth = SecurityContextHolder.getContext().authentication
        val principal = auth?.principal

        // Assessment completion endpoint: keyed by org extracted from the URL path
        if (isCompletionEndpoint(request)) {
            val orgKey = if (principal is UserDetailsImpl) {
                "completion:user:${principal.userId}"
            } else {
                "completion:ip:${clientIp(request)}"
            }
            return orgKey
        }

        // Authenticated user: keyed by user ID
        if (principal is UserDetailsImpl) {
            return "auth:${principal.userId}"
        }

        // Public / anonymous: keyed by IP
        return "public:${clientIp(request)}"
    }

    private fun createBucket(request: HttpServletRequest): Bucket {
        val limit = when {
            isCompletionEndpoint(request) -> COMPLETION_LIMIT
            SecurityContextHolder.getContext().authentication?.principal is UserDetailsImpl -> authenticatedLimit
            else -> publicLimit
        }

        val bandwidth = Bandwidth.builder()
            .capacity(limit)
            .refillIntervally(limit, WINDOW)
            .build()
        return Bucket.builder()
            .addLimit(bandwidth)
            .build()
    }

    private fun isCompletionEndpoint(request: HttpServletRequest): Boolean {
        return request.method == "POST" && request.requestURI.matches(COMPLETION_ENDPOINT_PATTERN)
    }

    private fun clientIp(request: HttpServletRequest): String {
        val forwarded = request.getHeader("X-Forwarded-For")
        return if (!forwarded.isNullOrBlank()) {
            forwarded.split(",").first().trim()
        } else {
            request.remoteAddr
        }
    }
}
