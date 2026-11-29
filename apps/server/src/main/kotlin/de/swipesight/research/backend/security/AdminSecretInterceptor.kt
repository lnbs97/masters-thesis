package de.swipesight.research.backend.security

import de.swipesight.research.backend.research.infrastructure.api.AdminForbiddenException
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor
import java.security.MessageDigest

// Guards everything under /admin/** (registered in WebConfig) with the shared
// secret from the X-Admin-Secret header, compared in constant time. An
// interceptor rather than a servlet filter on purpose: it runs after Spring MVC
// has applied the CORS headers, so the browser can read the 403 of a wrong
// secret instead of failing with an opaque network error.
@Component
class AdminSecretInterceptor(
    @param:Value("\${research.invite.admin-secret}") private val adminSecret: String
) : HandlerInterceptor {

    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        // A CORS preflight runs through the interceptors too, but never carries
        // the custom header.
        if (request.method == "OPTIONS") return true

        val candidate = request.getHeader(HEADER) ?: throw AdminForbiddenException()
        if (!MessageDigest.isEqual(candidate.toByteArray(), adminSecret.toByteArray())) {
            throw AdminForbiddenException()
        }
        return true
    }

    companion object {
        const val HEADER = "X-Admin-Secret"
    }
}
