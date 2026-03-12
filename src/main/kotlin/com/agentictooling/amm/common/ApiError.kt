package com.agentictooling.amm.common

import java.time.Instant

data class ApiError(
    val status: Int,
    val error: String,
    val message: String,
    val details: Map<String, Any>? = null,
    val timestamp: Instant = Instant.now(),
    val path: String
)
