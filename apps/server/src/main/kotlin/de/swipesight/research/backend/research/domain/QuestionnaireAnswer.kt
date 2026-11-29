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

@Entity
@Table(name = "questionnaire_answer", schema = "research")
class QuestionnaireAnswer(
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

    @Enumerated(EnumType.STRING)
    val item: QuestionnaireItem,

    val value: Int,

    @Column(name = "submitted_at")
    val submittedAt: Instant = Instant.now()
)
