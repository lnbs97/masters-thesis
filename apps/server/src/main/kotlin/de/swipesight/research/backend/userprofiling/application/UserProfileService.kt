package de.swipesight.research.backend.userprofiling.application

import de.swipesight.research.backend.shared.ItemEmbedding
import de.swipesight.research.backend.shared.UserProfileType
import org.springframework.stereotype.Service

// Entry point for Trip Planning: computes the user's profile in the
// shared ItemEmbedding space, regardless of which flow produced it.
@Service
class UserProfileService(
    private val swipeService: SwipeService,
    private val sliderProfileService: SliderProfileService
) {
    fun getUserProfile(userId: String, type: UserProfileType): ItemEmbedding = when (type) {
        UserProfileType.SWIPE -> swipeService.computeProfile(userId)
        UserProfileType.SLIDER -> sliderProfileService.computeProfile(userId)
        // BASELINE is ranked by popularity in TripPlanningService and never
        // resolved to an embedding profile.
        UserProfileType.BASELINE ->
            throw IllegalArgumentException("BASELINE has no ItemEmbedding profile")
    }
}
