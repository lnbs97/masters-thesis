package de.swipesight.research.backend.userprofiling.infrastructure.api

import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import de.swipesight.research.backend.research.domain.ParticipantId
import de.swipesight.research.backend.research.infrastructure.api.CurrentParticipant
import de.swipesight.research.backend.userprofiling.application.SliderProfileService
import de.swipesight.research.backend.userprofiling.application.SwipeService
import de.swipesight.research.backend.userprofiling.domain.SwipeType
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

data class SaveSwipeRequest(
    @field:NotBlank val poiId: String,
    val type: SwipeType
)

data class CategorySliderValueRequest(
    val category: PoiCategory,
    val value: Double
)

data class SaveSliderValuesRequest(
    @field:NotEmpty val sliderValues: List<CategorySliderValueRequest>
)

@RestController
class UserProfilingController(
    private val swipeService: SwipeService,
    private val sliderProfileService: SliderProfileService
) {
    // POST /api/swipes - records a single like/dislike swipe on a POI for the
    // participant of the current session.
    @PostMapping("/api/swipes")
    fun saveSwipe(
        @CurrentParticipant participantId: ParticipantId,
        @Valid @RequestBody request: SaveSwipeRequest
    ) {
        swipeService.saveSwipe(participantId.asUserId(), request.poiId, request.type)
    }

    // POST /api/slider-values - saves/updates the current participant's category
    // slider profile (one value per PoiCategory).
    @PostMapping("/api/slider-values")
    fun saveSliderValues(
        @CurrentParticipant participantId: ParticipantId,
        @Valid @RequestBody request: SaveSliderValuesRequest
    ) {
        sliderProfileService.saveSliderValues(
            participantId.asUserId(),
            request.sliderValues.map { it.category to it.value }
        )
    }
}
