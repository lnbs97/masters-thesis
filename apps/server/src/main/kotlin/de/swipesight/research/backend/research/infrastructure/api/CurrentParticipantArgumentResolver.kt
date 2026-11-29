package de.swipesight.research.backend.research.infrastructure.api

import de.swipesight.research.backend.research.domain.ParticipantId
import de.swipesight.research.backend.security.SessionAttributes
import de.swipesight.research.backend.security.UnauthenticatedException
import jakarta.servlet.http.HttpServletRequest
import org.springframework.core.MethodParameter
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer
import java.util.UUID

// Turns a `@CurrentParticipant participantId: ParticipantId` parameter into the
// participant id stored on the session. Registered in WebConfig.
class CurrentParticipantArgumentResolver : HandlerMethodArgumentResolver {

    override fun supportsParameter(parameter: MethodParameter): Boolean =
        parameter.hasParameterAnnotation(CurrentParticipant::class.java) &&
            parameter.parameterType == ParticipantId::class.java

    override fun resolveArgument(
        parameter: MethodParameter,
        mavContainer: ModelAndViewContainer?,
        webRequest: NativeWebRequest,
        binderFactory: WebDataBinderFactory?
    ): ParticipantId {
        val session = webRequest.getNativeRequest(HttpServletRequest::class.java)?.getSession(false)
        return when (val raw = session?.getAttribute(SessionAttributes.PARTICIPANT_ID)) {
            is UUID -> ParticipantId(raw)
            is String -> ParticipantId.of(raw)
            else -> throw UnauthenticatedException()
        }
    }
}
