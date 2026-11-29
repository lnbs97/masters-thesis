package de.swipesight.research.backend.web

import de.swipesight.research.backend.admin.application.ParticipantNotFoundException
import de.swipesight.research.backend.admin.application.RouteNotFoundException
import de.swipesight.research.backend.admin.application.TraceNotAvailableException
import de.swipesight.research.backend.research.domain.InvalidInviteTokenException
import de.swipesight.research.backend.research.domain.UnexpectedStepException
import de.swipesight.research.backend.research.infrastructure.api.AdminForbiddenException
import de.swipesight.research.backend.security.UnauthenticatedException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

// First global error mapping in the codebase. Scoped to the domain exceptions the
// research flow raises - bean-validation failures keep Spring's default 400.
@RestControllerAdvice
class ApiExceptionHandler {

    data class ErrorResponse(val error: String, val message: String)

    @ExceptionHandler(InvalidInviteTokenException::class)
    fun handleInvalidToken(ex: InvalidInviteTokenException): ResponseEntity<ErrorResponse> {
        val status = when (ex.reason) {
            InvalidInviteTokenException.Reason.NOT_FOUND -> HttpStatus.NOT_FOUND
            InvalidInviteTokenException.Reason.ALREADY_USED,
            InvalidInviteTokenException.Reason.EXPIRED -> HttpStatus.CONFLICT
        }
        val message = when (ex.reason) {
            InvalidInviteTokenException.Reason.NOT_FOUND ->
                "Invite link not recognised - please contact the study team."
            InvalidInviteTokenException.Reason.ALREADY_USED ->
                "This invite link has already been used - please contact the study team."
            InvalidInviteTokenException.Reason.EXPIRED ->
                "This invite link has expired - please contact the study team."
        }
        return ResponseEntity.status(status).body(ErrorResponse(ex.reason.name, message))
    }

    @ExceptionHandler(UnexpectedStepException::class)
    fun handleUnexpectedStep(ex: UnexpectedStepException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(HttpStatus.CONFLICT).body(
            ErrorResponse(
                "UNEXPECTED_STEP",
                "Expected step ${ex.expected}, not ${ex.received}."
            )
        )

    @ExceptionHandler(UnauthenticatedException::class)
    fun handleUnauthenticated(ex: UnauthenticatedException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(ErrorResponse("UNAUTHENTICATED", "No active study session."))

    @ExceptionHandler(AdminForbiddenException::class)
    fun handleAdminForbidden(ex: AdminForbiddenException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(ErrorResponse("FORBIDDEN", "Invalid admin secret."))

    @ExceptionHandler(ParticipantNotFoundException::class)
    fun handleParticipantNotFound(ex: ParticipantNotFoundException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ErrorResponse("PARTICIPANT_NOT_FOUND", "No participant with id ${ex.id}."))

    @ExceptionHandler(RouteNotFoundException::class)
    fun handleRouteNotFound(ex: RouteNotFoundException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ErrorResponse("ROUTE_NOT_FOUND", "No route with id ${ex.id}."))

    @ExceptionHandler(TraceNotAvailableException::class)
    fun handleTraceNotAvailable(ex: TraceNotAvailableException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ErrorResponse("NO_TRACE", "Route ${ex.id} has no stored recommendation trace."))
}
