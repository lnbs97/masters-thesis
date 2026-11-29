package de.swipesight.research.backend.admin.application

import de.swipesight.research.backend.poicatalog.domain.Poi
import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import de.swipesight.research.backend.poicatalog.domain.PoiRepository
import de.swipesight.research.backend.research.domain.Participant
import de.swipesight.research.backend.research.domain.ParticipantRepository
import de.swipesight.research.backend.research.domain.QuestionnaireAnswer
import de.swipesight.research.backend.research.domain.QuestionnaireAnswerRepository
import de.swipesight.research.backend.research.domain.RouteResult
import de.swipesight.research.backend.research.domain.RouteResultRepository
import de.swipesight.research.backend.research.domain.StepCompletionRepository
import de.swipesight.research.backend.research.domain.StudyStep
import de.swipesight.research.backend.tripplanning.domain.GeneratedRoute
import de.swipesight.research.backend.tripplanning.domain.GeneratedRouteRepository
import de.swipesight.research.backend.tripplanning.domain.RecommendationTrace
import de.swipesight.research.backend.userprofiling.domain.SliderProfileRepository
import de.swipesight.research.backend.userprofiling.domain.Swipe
import de.swipesight.research.backend.userprofiling.domain.SwipeRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.UUID

class ParticipantNotFoundException(val id: UUID) : RuntimeException("participant $id not found")

class RouteNotFoundException(val id: UUID) : RuntimeException("route $id not found")

// The route exists but predates trace storage (migration V16).
class TraceNotAvailableException(val id: UUID) : RuntimeException("route $id has no trace")

// A swipe with the POI it was about; `poi` is null if the POI left the catalog.
data class SwipeWithPoi(val swipe: Swipe, val poi: Poi?)

// The route a participant was shown in one study block.
data class BlockRoute(val result: RouteResult, val route: GeneratedRoute)

// The value a participant set for one category, from 0 to 1.
data class SliderValue(val category: PoiCategory, val value: Double)

// How long a participant spent on a study step: the time since the previous step
// was completed. Null for the first step, which has no earlier completion.
data class StepTime(val step: StudyStep, val completedAt: Instant, val duration: Duration?)

// A route's stored recommendation trace, resolved against the catalog. `result`
// links the route to the participant and block that saw it, if it was shown.
data class RouteTraceData(
    val route: GeneratedRoute,
    val trace: RecommendationTrace,
    val result: RouteResult?,
    val candidates: List<ExplainedCandidate>
)

// Read-only view across bounded contexts for the admin UI. Joins by
// id in application code - the contexts keep no references to each other.
@Service
@Transactional(readOnly = true)
class AdminQueryService(
    private val participantRepository: ParticipantRepository,
    private val swipeRepository: SwipeRepository,
    private val sliderProfileRepository: SliderProfileRepository,
    private val questionnaireAnswerRepository: QuestionnaireAnswerRepository,
    private val routeResultRepository: RouteResultRepository,
    private val stepCompletionRepository: StepCompletionRepository,
    private val generatedRouteRepository: GeneratedRouteRepository,
    private val poiRepository: PoiRepository
) {
    // Newest first.
    fun participants(): List<Participant> = participantRepository.findAll().sortedByDescending { it.createdAt }

    fun participant(id: UUID): Participant =
        participantRepository.findById(id).orElseThrow { ParticipantNotFoundException(id) }

    // In the order the participant swiped.
    fun swipes(participant: Participant): List<SwipeWithPoi> {
        val swipes = swipeRepository.findByUserId(participant.id.toString()).sortedBy { it.swipedAt }
        val poisById = poiRepository.findAllById(swipes.map { it.poiId }.toSet()).associateBy { it.id }
        return swipes.map { SwipeWithPoi(it, poisById[it.poiId]) }
    }

    // Empty until the participant has saved the sliders. CategoryVector follows the
    // declaration order of PoiCategory.
    fun sliderValues(participant: Participant): List<SliderValue> {
        val profile = sliderProfileRepository.findById(participant.id.toString()).orElse(null) ?: return emptyList()
        return PoiCategory.entries.map { SliderValue(it, profile.categoryVector.values[it.ordinal].toDouble()) }
    }

    fun questionnaireAnswers(participant: Participant): List<QuestionnaireAnswer> =
        questionnaireAnswerRepository.findByParticipantId(participant.id)

    // Ordered by block position. A route result whose route is missing is skipped.
    fun routes(participant: Participant): List<BlockRoute> {
        val results = routeResultRepository.findByParticipantId(participant.id).sortedBy { it.blockPosition }
        val routesById = generatedRouteRepository.findAllById(results.map { it.routeId }).associateBy { it.id }
        return results.mapNotNull { result -> routesById[result.routeId]?.let { BlockRoute(result, it) } }
    }

    // In the order of the study protocol.
    fun stepTimes(participant: Participant): List<StepTime> {
        val completions = stepCompletionRepository.findByParticipantId(participant.id).sortedBy { it.step.ordinal }
        return completions.mapIndexed { index, completion ->
            val previous = completions.getOrNull(index - 1)
            StepTime(
                step = completion.step,
                completedAt = completion.completedAt,
                duration = previous?.let { Duration.between(it.completedAt, completion.completedAt) }
            )
        }
    }

    fun routeTrace(routeId: UUID): RouteTraceData {
        val route = generatedRouteRepository.findById(routeId).orElseThrow { RouteNotFoundException(routeId) }
        val trace = route.trace ?: throw TraceNotAvailableException(routeId)
        val poisById = poiRepository.findAllById(trace.candidates.map { it.poiId }).associateBy { it.id }
        return RouteTraceData(
            route = route,
            trace = trace,
            result = routeResultRepository.findFirstByRouteId(routeId),
            candidates = TraceExplainer.explain(trace, poisById)
        )
    }

    fun pois(): List<Poi> = poiRepository.findAll()

    fun poi(id: String): Poi? = poiRepository.findById(id).orElse(null)
}
