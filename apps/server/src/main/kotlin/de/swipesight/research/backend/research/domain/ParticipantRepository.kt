package de.swipesight.research.backend.research.domain

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface ParticipantRepository : JpaRepository<Participant, UUID> {
    fun findByInviteToken(inviteToken: String): Participant?
}
