package de.swipesight.research.backend.poicatalog.domain

import de.swipesight.research.backend.shared.CategoryVector
import de.swipesight.research.backend.shared.ItemEmbedding
import jakarta.persistence.*
import org.geolatte.geom.G2D
import org.geolatte.geom.Point

@Entity
@Table(name = "poi", schema = "poi_catalog")
class Poi(
    @Id
    val id: String, // wikidata id
    var displayName: String?,
    @Enumerated(EnumType.STRING)
    var category: PoiCategory,
    @Column(columnDefinition = "geometry(Point,4326)")
    var location: Point<G2D>?,
    var popularityScore: Double,
    @Embedded
    var categoryVector: CategoryVector,
    @Embedded
    var itemEmbedding: ItemEmbedding,
    @ElementCollection
    @CollectionTable(
        name = "poi_photo",
        schema = "poi_catalog",
        joinColumns = [JoinColumn(name = "poi_id")]
    )
    var photos: MutableList<Photo> = mutableListOf(),
    var description: String? = null,
    var visitDurationMinutes: Int? = null
) {
    fun hasCompletePhotoSet(): Boolean = photos.isNotEmpty()
}