package com.agentictooling.amm.common

import com.agentictooling.amm.auth.UserDetailsImpl
import org.springframework.security.access.AccessDeniedException
import java.util.UUID

/**
 * Verifies the authenticated user has access to the given organization.
 * ADMIN users can access any organization. Regular users must have the
 * orgId in their orgIds list.
 */
fun UserDetailsImpl.verifyOrgAccess(orgId: UUID) {
    if (roles.contains("ADMIN")) return
    if (orgId !in orgIds) {
        throw AccessDeniedException("You do not have access to organization $orgId")
    }
}
