package de.swipesight.research.backend.research.domain

// Raised while redeeming an invite token. `reason` lets the API layer pick the
// status code and a frontend-friendly message.
class InvalidInviteTokenException(val reason: Reason) : RuntimeException(reason.name) {
    enum class Reason { NOT_FOUND, ALREADY_USED, EXPIRED }
}

// Raised when an `advance` call reports a step that is not the one the
// participant is currently on - guards against skipping or replaying steps.
class UnexpectedStepException(
    val expected: StudyStep,
    val received: StudyStep?
) : RuntimeException("expected step $expected but got $received")
