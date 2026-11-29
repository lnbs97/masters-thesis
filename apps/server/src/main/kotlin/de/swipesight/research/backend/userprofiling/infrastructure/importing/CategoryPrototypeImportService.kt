package de.swipesight.research.backend.userprofiling.infrastructure.importing

import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import de.swipesight.research.backend.shared.ItemEmbedding
import de.swipesight.research.backend.userprofiling.domain.CategoryPrototype
import de.swipesight.research.backend.userprofiling.domain.CategoryPrototypeRepository
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CategoryPrototypeImportService(
    private val jdbc: NamedParameterJdbcTemplate,
    private val categoryPrototypeRepository: CategoryPrototypeRepository
) {
    // "other" has no counterpart in PoiCategory / CategoryVector and is
    // excluded from the slider -> user-vector projection by design.
    @Transactional
    fun importAll(): Int {
        val prototypes = jdbc.query(
            """select category, embedding::text as embedding_text
               from import.category_prototype
               where category <> 'other'""",
            emptyMap<String, Any>()
        ) { rs, _ ->
            CategoryPrototype(
                category = PoiCategory.valueOf(rs.getString("category").uppercase()),
                itemEmbedding = ItemEmbedding(
                    rs.getString("embedding_text").trim('[', ']').split(",").map { it.trim().toFloat() }.toFloatArray()
                )
            )
        }
        categoryPrototypeRepository.saveAll(prototypes)
        return prototypes.size
    }
}
