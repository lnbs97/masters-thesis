package de.swipesight.research.backend.research.domain

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface RouteResultRepository : JpaRepository<RouteResult, UUID> {
    fun findByParticipantId(participantId: UUID): List<RouteResult>

    fun findFirstByRouteId(routeId: UUID): RouteResult?

    fun deleteByParticipantIdAndBlockPosition(participantId: UUID, blockPosition: Int)
}
