package de.swipesight.research.backend.security

// Keys stored on the technical HttpSession. PARTICIPANT_ID holds a java.util.UUID
// (the Participant aggregate id) and is the single source of participant identity
// for every /api/** request.
object SessionAttributes {
    const val PARTICIPANT_ID = "participantId"
}
