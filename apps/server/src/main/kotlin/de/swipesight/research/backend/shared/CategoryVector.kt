package de.swipesight.research.backend.shared

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import org.hibernate.annotations.Array
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

/**
 * One value per named category (Nature, Art, ...), filled from the sliders.
 * Has no similarity operation: it is turned into an [ItemEmbedding] via the
 * category prototypes, and matching happens only in that space.
 */
@Embeddable
data class CategoryVector(
    @JdbcTypeCode(SqlTypes.VECTOR)
    @Array(length = DIMENSIONS)
    @Column(name = "category_vector")
    val values: FloatArray
) {
    init {
        require(values.size == DIMENSIONS) {
            "CategoryVector must have exactly $DIMENSIONS dimensions, got ${values.size}"
        }
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is CategoryVector && values.contentEquals(other.values))

    override fun hashCode(): Int = values.contentHashCode()

    companion object {
        const val DIMENSIONS = 8
    }
}