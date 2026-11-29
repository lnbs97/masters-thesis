package de.swipesight.research.backend.research.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

// Links a participant's study block to the route they were shown. References
// trip_planning.generated_route.id by raw UUID rather than a Kotlin/JPA
// association, so research stays free of a dependency on the Trip Planning
// context - the same relationship Swipe/SliderProfile already have to
// Participant via a plain userId string.
@Entity
@Table(name = "route_result", schema = "research")
class RouteResult(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID? = null,

    @Column(name = "participant_id")
    val participantId: UUID,

    @Column(name = "block_position")
    val blockPosition: Int,

    @Enumerated(EnumType.STRING)
    @Column(name = "block_type")
    val blockType: BlockType,

    @Column(name = "route_id")
    val routeId: UUID,

    @Column(name = "recorded_at")
    val recordedAt: Instant = Instant.now()
)
