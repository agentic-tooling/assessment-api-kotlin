package com.agentictooling.amm.common

private val NON_SLUG_CHARS = Regex("[^a-z0-9\\s-]")
private val WHITESPACE = Regex("\\s+")
private val CONSECUTIVE_HYPHENS = Regex("-+")

/**
 * Converts a string into a URL-friendly slug.
 * Lowercases the string, removes non-alphanumeric characters (except spaces and hyphens),
 * replaces whitespace with hyphens, and collapses consecutive hyphens.
 */
fun String.toSlug(): String =
    this.lowercase()
        .replace(NON_SLUG_CHARS, "")
        .replace(WHITESPACE, "-")
        .replace(CONSECUTIVE_HYPHENS, "-")
        .trim('-')
