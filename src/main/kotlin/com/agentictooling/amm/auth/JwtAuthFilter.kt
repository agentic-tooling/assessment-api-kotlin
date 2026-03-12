package com.agentictooling.amm.auth

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.util.UUID

@Component
class JwtAuthFilter(
    private val jwtService: JwtService
) : OncePerRequestFilter() {

    private val log = LoggerFactory.getLogger(JwtAuthFilter::class.java)

    companion object {
        private const val BEARER_PREFIX = "Bearer "
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        val path = request.servletPath
        return path == "/health" ||
            path.startsWith("/api/v1/auth/") ||
            (request.method == "GET" && path.startsWith("/api/v1/dimensions")) ||
            path.startsWith("/swagger-ui") ||
            path.startsWith("/v3/api-docs") ||
            path.startsWith("/api-docs")
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val authHeader = request.getHeader("Authorization")

        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response)
            return
        }

        val token = authHeader.substring(BEARER_PREFIX.length)

        try {
            val claims = jwtService.validateToken(token)

            val userId = UUID.fromString(claims.subject)
            val email = claims.get("email", String::class.java) ?: ""

            @Suppress("UNCHECKED_CAST")
            val roles = (claims.get("roles", List::class.java) as? List<String>) ?: emptyList()

            @Suppress("UNCHECKED_CAST")
            val orgIds = (claims.get("orgIds", List::class.java) as? List<String>)
                ?.map { UUID.fromString(it) }
                ?: emptyList()

            val principal = UserDetailsImpl(
                userId = userId,
                email = email,
                roles = roles,
                orgIds = orgIds
            )

            val authentication = UsernamePasswordAuthenticationToken(
                principal,
                null,
                principal.authorities
            )
            authentication.details = WebAuthenticationDetailsSource().buildDetails(request)

            SecurityContextHolder.getContext().authentication = authentication
        } catch (ex: Exception) {
            log.debug("JWT validation failed: {}", ex.message)
            // Do not set authentication — Spring Security will reject the request
        }

        filterChain.doFilter(request, response)
    }
}
