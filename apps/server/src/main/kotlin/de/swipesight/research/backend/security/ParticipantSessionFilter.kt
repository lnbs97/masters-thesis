package de.swipesight.research.backend.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

// The only authentication in the app: every /api/** request must carry a session
// bound to a participant by a redeemed invite (see StudySessionService.redeem).
// /invite/** and everything else stay open. CORS preflight (OPTIONS) passes
// through untouched. Deliberately session-based, no Spring Security - the study
// has ~5 participants and no PII; documented as an accepted limitation.
@Component
@Order(0)
class ParticipantSessionFilter : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        if (request.method == "OPTIONS" || !request.requestURI.startsWith("/api/")) {
            filterChain.doFilter(request, response)
            return
        }

        val participantId = request.getSession(false)?.getAttribute(SessionAttributes.PARTICIPANT_ID)
        if (participantId == null) {
            response.status = HttpServletResponse.SC_UNAUTHORIZED
            response.contentType = "application/json"
            response.writer.write("""{"error":"UNAUTHENTICATED","message":"No active study session"}""")
            return
        }

        filterChain.doFilter(request, response)
    }
}
