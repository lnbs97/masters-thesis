package de.swipesight.research.backend.security

// Thrown when a request that needs a participant identity has no active session.
// The ParticipantSessionFilter already blocks unauthenticated /api/** calls; this
// is the defensive path for the argument resolver.
class UnauthenticatedException : RuntimeException("no active study session")
