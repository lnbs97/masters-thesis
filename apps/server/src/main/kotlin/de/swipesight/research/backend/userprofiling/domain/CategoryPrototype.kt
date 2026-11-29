package de.swipesight.research.backend.userprofiling.domain

import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import de.swipesight.research.backend.shared.ItemEmbedding
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table

// The 1024D embedding representing "typical" content for a POI category,
// used to project slider values into item embedding space. Imported from
// import.category_prototype - see CategoryPrototypeImportService.
@Entity
@Table(name = "category_prototype", schema = "user_profiling")
class CategoryPrototype(
    @Id
    @Enumerated(EnumType.STRING)
    val category: PoiCategory,
    @Embedded
    val itemEmbedding: ItemEmbedding
)
