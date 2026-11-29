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

// When a participant completed a study step. The time spent on a step is the
// difference to the completion of the previous step, so the elicitation steps
// are measured the same way for Swipe and Slider.
@Entity
@Table(name = "step_completion", schema = "research")
class StepCompletion(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID? = null,

    @Column(name = "participant_id")
    val participantId: UUID,

    @Enumerated(EnumType.STRING)
    val step: StudyStep,

    @Column(name = "completed_at")
    val completedAt: Instant = Instant.now()
)
