package de.swipesight.research.backend.research.infrastructure.api

import de.swipesight.research.backend.research.application.InviteService
import org.springframework.beans.factory.annotation.Value
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

data class CreateInvitesRequest(val label: String? = null, val count: Int = 1)

data class InviteResponse(
    val token: String,
    val inviteLink: String
)

// Wrong / missing admin secret on any /admin/** request.
class AdminForbiddenException : RuntimeException("invalid admin secret")

// Non-public invite creation. Guarded by the shared admin secret
// (AdminSecretInterceptor on /admin/**), not the session filter.
@RestController
class AdminInviteController(
    private val inviteService: InviteService,
    @param:Value("\${research.invite.link-base}") private val linkBase: String
) {
    @PostMapping("/admin/invites")
    fun create(@RequestBody(required = false) request: CreateInvitesRequest?): List<InviteResponse> {
        val count = (request?.count ?: 1).coerceIn(1, 50)
        return (1..count).map {
            val participant = inviteService.createInvite(request?.label)
            InviteResponse(
                token = participant.inviteToken,
                inviteLink = "$linkBase/${participant.inviteToken}"
            )
        }
    }
}
