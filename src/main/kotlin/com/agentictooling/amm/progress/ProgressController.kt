package com.agentictooling.amm.progress

import com.agentictooling.amm.auth.UserDetailsImpl
import com.agentictooling.amm.common.verifyOrgAccess
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
class ProgressController(
    private val progressService: ProgressService
) {

    @GetMapping("/api/v1/organizations/{orgId}/progress")
    fun getProgress(
        @PathVariable orgId: UUID,
        @RequestParam(required = false) dimension: String?,
        @AuthenticationPrincipal user: UserDetailsImpl
    ): ResponseEntity<List<ProgressEntry>> {
        user.verifyOrgAccess(orgId)

        val entries = progressService.getProgress(orgId, dimension)
        return ResponseEntity.ok(entries)
    }
}
