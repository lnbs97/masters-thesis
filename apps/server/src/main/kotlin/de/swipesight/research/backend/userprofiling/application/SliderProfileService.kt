package de.swipesight.research.backend.userprofiling.application

import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import de.swipesight.research.backend.shared.CategoryVector
import de.swipesight.research.backend.shared.ItemEmbedding
import de.swipesight.research.backend.userprofiling.domain.CategoryPrototypeRepository
import de.swipesight.research.backend.userprofiling.domain.SliderProfile
import de.swipesight.research.backend.userprofiling.domain.SliderProfileRepository
import org.springframework.stereotype.Service

@Service
class SliderProfileService(
    private val sliderProfileRepository: SliderProfileRepository,
    private val categoryPrototypeRepository: CategoryPrototypeRepository
) {
    // Slider values must cover exactly the 8 POI categories, no more, no
    // less - CategoryVector's dimensions follow PoiCategory's declaration
    // order, the same order PoiImportService uses to build a Poi's
    // categoryVector from ETL data.
    fun saveSliderValues(userId: String, values: List<Pair<PoiCategory, Double>>) {
        val byCategory = values.toMap()
        require(byCategory.size == values.size && byCategory.keys == PoiCategory.entries.toSet()) {
            "Slider values must cover exactly the ${PoiCategory.entries.size} POI categories, got ${values.map { it.first }}"
        }
        val categoryVector = CategoryVector(
            PoiCategory.entries.map { byCategory.getValue(it).toFloat() }.toFloatArray()
        )
        sliderProfileRepository.save(SliderProfile(userId = userId, categoryVector = categoryVector))
    }

    // user_vec = normalize(sum_dim(slider[dim] * normalize(prototype[dim]))).
    // No saved slider values -> zero vector, like sliders that are all at 0.
    // Every candidate then scores 0, so the study UI requires one value above 0.
    fun computeProfile(userId: String): ItemEmbedding {
        val sliderProfile = sliderProfileRepository.findById(userId).orElse(null) ?: return ItemEmbedding.ZERO
        val prototypesByCategory = categoryPrototypeRepository.findAll().associateBy { it.category }

        val weightedPrototypes = PoiCategory.entries.map { category ->
            val sliderValue = sliderProfile.categoryVector.values[category.ordinal].toDouble()
            val prototype = prototypesByCategory.getValue(category).itemEmbedding
            prototype.normalize() * sliderValue
        }

        return weightedPrototypes.reduce { acc, e -> acc + e }.normalize()
    }
}
