package de.swipesight.research.backend.shared

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import org.hibernate.annotations.Array
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import kotlin.math.sqrt

/**
 * Embedding without interpretable dimensions. For POIs computed from the
 * Wikipedia intro, for users built from the slider values via the category
 * prototypes (Slider) or from the swipes (Swipe). The only vector type on
 * which similarity is computed.
 */
@Embeddable
data class ItemEmbedding(
    @JdbcTypeCode(SqlTypes.VECTOR)
    @Array(length = DIMENSIONS)
    @Column(name = "item_embedding")
    val values: FloatArray
) {
    init {
        require(values.size == DIMENSIONS) {
            "ItemEmbedding must have exactly $DIMENSIONS dimensions, got ${values.size}"
        }
    }

    /** Cosine similarity to another item embedding. Higher = better match. */
    fun cosineSimilarity(other: ItemEmbedding): Double {
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in values.indices) {
            dot += values[i] * other.values[i]
            normA += values[i] * values[i]
            normB += other.values[i] * other.values[i]
        }
        return if (normA == 0.0 || normB == 0.0) 0.0 else dot / (sqrt(normA) * sqrt(normB))
    }

    /** Unit vector in the same direction. The zero vector normalizes to itself. */
    fun normalize(): ItemEmbedding {
        val norm = sqrt(values.sumOf { (it * it).toDouble() })
        return if (norm == 0.0) this else ItemEmbedding(FloatArray(DIMENSIONS) { (values[it] / norm).toFloat() })
    }

    operator fun plus(other: ItemEmbedding): ItemEmbedding =
        ItemEmbedding(FloatArray(DIMENSIONS) { values[it] + other.values[it] })

    operator fun minus(other: ItemEmbedding): ItemEmbedding =
        ItemEmbedding(FloatArray(DIMENSIONS) { values[it] - other.values[it] })

    operator fun times(scalar: Double): ItemEmbedding =
        ItemEmbedding(FloatArray(DIMENSIONS) { (values[it] * scalar).toFloat() })

    override fun equals(other: Any?): Boolean =
        this === other || (other is ItemEmbedding && values.contentEquals(other.values))

    override fun hashCode(): Int = values.contentHashCode()

    companion object {
        const val DIMENSIONS = 1024
        val ZERO = ItemEmbedding(FloatArray(DIMENSIONS))

        /** Componentwise mean. Empty input yields [ZERO], letting callers skip a special case. */
        fun mean(embeddings: List<ItemEmbedding>): ItemEmbedding =
            if (embeddings.isEmpty()) ZERO else embeddings.reduce { acc, e -> acc + e } * (1.0 / embeddings.size)
    }
}