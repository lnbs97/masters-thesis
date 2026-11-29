package de.swipesight.research.backend.research.infrastructure.api

// Injects the ParticipantId of the current session into a controller method
// parameter. Resolved server-side only (see CurrentParticipantArgumentResolver);
// no endpoint ever takes a participant id from the request.
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
annotation class CurrentParticipant
