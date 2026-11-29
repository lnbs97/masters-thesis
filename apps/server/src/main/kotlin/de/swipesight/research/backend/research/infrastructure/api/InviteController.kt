package de.swipesight.research.backend.research.infrastructure.api

import de.swipesight.research.backend.research.application.StudySessionService
import de.swipesight.research.backend.research.domain.StudyStep
import de.swipesight.research.backend.security.SessionAttributes
import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RestController

data class RedeemResponse(val currentStep: StudyStep)

@RestController
class InviteController(
    private val studySessionService: StudySessionService
) {
    // POST /invite/{token} - the only public endpoint. Starts the technical auth
    // session, consumes the token (single-use), and returns the starting step
    // (always WELCOME on first login). The JSESSIONID cookie is set by the
    // container with the flags from application.properties.
    @PostMapping("/invite/{token}")
    fun redeem(@PathVariable token: String, request: HttpServletRequest): RedeemResponse {
        val session = request.getSession(true)
        try {
            val participant = studySessionService.redeem(token, session.id)
            session.setAttribute(SessionAttributes.PARTICIPANT_ID, participant.id)
            return RedeemResponse(participant.currentStep)
        } catch (ex: RuntimeException) {
            session.invalidate()
            throw ex
        }
    }
}
