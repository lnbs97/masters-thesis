package de.swipesight.research.backend.userprofiling.application

import de.swipesight.research.backend.poicatalog.domain.PoiRepository
import de.swipesight.research.backend.shared.ItemEmbedding
import de.swipesight.research.backend.userprofiling.domain.Swipe
import de.swipesight.research.backend.userprofiling.domain.SwipeRepository
import de.swipesight.research.backend.userprofiling.domain.SwipeType
import org.springframework.stereotype.Service

@Service
class SwipeService(
    private val swipeRepository: SwipeRepository,
    private val poiRepository: PoiRepository
) {
    // Weight given to disliked items - pulls the profile away from what
    // the user disliked. Starting value, pending experimentation (see
    // Lops et al. 2011, content-based recommendation survey).
    private val negativeFeedbackWeight = 0.5

    fun saveSwipe(userId: String, poiId: String, type: SwipeType) {
        swipeRepository.save(Swipe(userId = userId, poiId = poiId, type = type))
    }

    // Rocchio item profile: user_vec = normalize(mean(liked) - alpha * mean(disliked)).
    // No likes and/or no dislikes fall back to a zero vector for that
    // term (ItemEmbedding.mean of an empty list), so a user with no
    // swipes at all gets a zero profile - same graceful fallback to the
    // popularity baseline as an all-zero slider profile.
    fun computeProfile(userId: String): ItemEmbedding {
        val swipes = swipeRepository.findByUserId(userId)
        val liked = embeddingsFor(swipes, SwipeType.LIKE)
        val disliked = embeddingsFor(swipes, SwipeType.DISLIKE)

        val profile = ItemEmbedding.mean(liked) - ItemEmbedding.mean(disliked) * negativeFeedbackWeight
        return profile.normalize()
    }

    private fun embeddingsFor(swipes: List<Swipe>, type: SwipeType): List<ItemEmbedding> {
        val poiIds = swipes.filter { it.type == type }.map { it.poiId }
        return poiRepository.findAllById(poiIds).map { it.itemEmbedding }
    }
}
