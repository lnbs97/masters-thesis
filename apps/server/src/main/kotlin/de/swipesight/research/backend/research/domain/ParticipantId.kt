package de.swipesight.research.backend.research.domain

import java.util.UUID

// Type-safe handle for the participant behind the current session. Resolved
// server-side from the auth session only (see CurrentParticipantArgumentResolver)
// - never accepted as a request parameter. asUserId() is the string other
// contexts (user profiling, trip planning) persist as their `userId`.
//
// A plain data class, not an inline value class: Spring MVC's Kotlin support
// mishandles value-class types returned from a custom argument resolver.
data class ParticipantId(val value: UUID) {
    fun asUserId(): String = value.toString()

    companion object {
        fun of(raw: String): ParticipantId = ParticipantId(UUID.fromString(raw))
    }
}
