package com.agentictooling.amm.config

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import jakarta.servlet.FilterChain
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse

class RateLimitFilterTest {

    private val objectMapper: ObjectMapper = jacksonObjectMapper()
    private lateinit var filter: RateLimitFilter
    private lateinit var filterChain: FilterChain

    @BeforeEach
    fun setUp() {
        // Low limits to make testing feasible: 3 authenticated, 2 public
        filter = RateLimitFilter(
            authenticatedLimit = 3,
            publicLimit = 2,
            objectMapper = objectMapper
        )
        filterChain = FilterChain { _, _ -> }
    }

    private fun createRequest(
        method: String = "GET",
        uri: String = "/api/v1/organizations",
        remoteAddr: String = "127.0.0.1"
    ): MockHttpServletRequest {
        val request = MockHttpServletRequest(method, uri)
        request.remoteAddr = remoteAddr
        return request
    }

    @Nested
    inner class RequestsWithinLimit {

        @Test
        fun `first request passes through with remaining tokens header`() {
            val request = createRequest()
            val response = MockHttpServletResponse()

            filter.doFilter(request, response, filterChain)

            assertNotEquals(429, response.status)
            val remaining = response.getHeader("X-Rate-Limit-Remaining")
            assertNotNull(remaining)
            assertEquals("1", remaining)
        }

        @Test
        fun `multiple requests within limit all pass through`() {
            val responses = (1..2).map {
                val response = MockHttpServletResponse()
                filter.doFilter(createRequest(), response, filterChain)
                response
            }

            responses.forEach { response ->
                assertNotEquals(429, response.status)
            }
        }
    }

    @Nested
    inner class ExceedingLimit {

        @Test
        fun `request exceeding public limit returns 429`() {
            // Public limit is 2, so 3rd request should fail
            repeat(2) {
                val response = MockHttpServletResponse()
                filter.doFilter(createRequest(), response, filterChain)
                assertNotEquals(429, response.status)
            }

            val response = MockHttpServletResponse()
            filter.doFilter(createRequest(), response, filterChain)

            assertEquals(429, response.status)
            assertEquals("application/json", response.contentType)
            assertTrue(response.contentAsString.contains("Rate limit exceeded"))
        }

        @Test
        fun `429 response includes rate limit headers`() {
            repeat(2) {
                filter.doFilter(createRequest(), MockHttpServletResponse(), filterChain)
            }

            val response = MockHttpServletResponse()
            filter.doFilter(createRequest(), response, filterChain)

            assertEquals(429, response.status)
            assertEquals("0", response.getHeader("X-Rate-Limit-Remaining"))
            assertNotNull(response.getHeader("X-Rate-Limit-Reset"))
        }
    }

    @Nested
    inner class RemainingHeaderDecrement {

        @Test
        fun `X-Rate-Limit-Remaining header decrements with each request`() {
            // Public limit is 2, so first request should show 1 remaining, second shows 0
            val response1 = MockHttpServletResponse()
            filter.doFilter(createRequest(), response1, filterChain)
            assertEquals("1", response1.getHeader("X-Rate-Limit-Remaining"))

            val response2 = MockHttpServletResponse()
            filter.doFilter(createRequest(), response2, filterChain)
            assertEquals("0", response2.getHeader("X-Rate-Limit-Remaining"))
        }
    }

    @Nested
    inner class IpIsolation {

        @Test
        fun `different IPs have separate rate limit buckets`() {
            // Exhaust limit for IP 1
            repeat(2) {
                filter.doFilter(createRequest(remoteAddr = "10.0.0.1"), MockHttpServletResponse(), filterChain)
            }

            // IP 2 should still have capacity
            val response = MockHttpServletResponse()
            filter.doFilter(createRequest(remoteAddr = "10.0.0.2"), response, filterChain)

            assertNotEquals(429, response.status)
        }
    }

    @Nested
    inner class XForwardedFor {

        @Test
        fun `uses X-Forwarded-For header for client IP when present`() {
            // Exhaust limit for forwarded IP 192.168.1.1
            repeat(2) {
                val request = createRequest(remoteAddr = "10.0.0.1")
                request.addHeader("X-Forwarded-For", "192.168.1.1, 10.0.0.1")
                filter.doFilter(request, MockHttpServletResponse(), filterChain)
            }

            // Same forwarded IP should be blocked
            val blockedRequest = createRequest(remoteAddr = "10.0.0.1")
            blockedRequest.addHeader("X-Forwarded-For", "192.168.1.1, 10.0.0.1")
            val blockedResponse = MockHttpServletResponse()
            filter.doFilter(blockedRequest, blockedResponse, filterChain)
            assertEquals(429, blockedResponse.status)

            // Different forwarded IP should pass
            val allowedRequest = createRequest(remoteAddr = "10.0.0.1")
            allowedRequest.addHeader("X-Forwarded-For", "192.168.1.2, 10.0.0.1")
            val allowedResponse = MockHttpServletResponse()
            filter.doFilter(allowedRequest, allowedResponse, filterChain)
            assertNotEquals(429, allowedResponse.status)
        }
    }

    @Nested
    inner class ResetHeader {

        @Test
        fun `X-Rate-Limit-Reset header is present on successful requests`() {
            val response = MockHttpServletResponse()
            filter.doFilter(createRequest(), response, filterChain)

            val reset = response.getHeader("X-Rate-Limit-Reset")
            assertNotNull(reset)
            assertTrue(reset!!.toLong() > 0)
        }
    }
}
