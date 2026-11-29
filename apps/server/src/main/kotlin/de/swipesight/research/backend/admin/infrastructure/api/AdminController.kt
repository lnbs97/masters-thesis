package de.swipesight.research.backend.admin.infrastructure.api

import de.swipesight.research.backend.admin.application.AdminQueryService
import de.swipesight.research.backend.admin.application.BlockRoute
import de.swipesight.research.backend.admin.application.ExplainedCandidate
import de.swipesight.research.backend.admin.application.RouteTraceData
import de.swipesight.research.backend.admin.application.SliderValue
import de.swipesight.research.backend.admin.application.StepTime
import de.swipesight.research.backend.admin.application.SwipeWithPoi
import de.swipesight.research.backend.poicatalog.domain.Poi
import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import de.swipesight.research.backend.research.domain.BlockType
import de.swipesight.research.backend.research.domain.Participant
import de.swipesight.research.backend.research.domain.QuestionnaireAnswer
import de.swipesight.research.backend.research.domain.QuestionnaireItem
import de.swipesight.research.backend.research.domain.StudyStep
import de.swipesight.research.backend.research.domain.TokenStatus
import de.swipesight.research.backend.shared.TransportMode
import de.swipesight.research.backend.shared.UserProfileType
import de.swipesight.research.backend.tripplanning.domain.RankingMethod
import de.swipesight.research.backend.tripplanning.infrastructure.api.GenerateRouteResponse
import de.swipesight.research.backend.tripplanning.infrastructure.api.toResponse
import de.swipesight.research.backend.userprofiling.domain.SwipeType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.UUID

data class ParticipantSummaryResponse(
    val id: UUID,
    val label: String?,
    val tokenStatus: TokenStatus,
    val currentStep: StudyStep,
    val completedStepCount: Int,
    val totalStepCount: Int,
    val createdAt: Instant,
    val completedAt: Instant?
)

data class SwipeEntryResponse(
    val position: Int,
    val poiId: String,
    val poiName: String?,
    val category: PoiCategory?,
    val photoUrl: String?,
    val type: SwipeType,
    val swipedAt: Instant
)

data class QuestionnaireAnswerResponse(val item: QuestionnaireItem, val value: Int)

data class QuestionnaireBlockResponse(
    val blockPosition: Int,
    val blockType: BlockType,
    val answers: List<QuestionnaireAnswerResponse>,
    val submittedAt: Instant
)

data class BlockRouteResponse(
    val blockPosition: Int,
    val blockType: BlockType,
    val profileType: UserProfileType,
    val radiusMeters: Double,
    val transportMode: TransportMode,
    val durationMinutes: Int,
    // Null for routes generated before the trace recorded it.
    val generationMillis: Long?,
    val route: GenerateRouteResponse
)

data class SliderValueResponse(val category: PoiCategory, val value: Double)

data class StepTimeResponse(
    val step: StudyStep,
    val completedAt: Instant,
    // Null for the first step of a participant.
    val durationSeconds: Long?
)

data class ParticipantDetailResponse(
    val participant: ParticipantSummaryResponse,
    val swipes: List<SwipeEntryResponse>,
    val sliderValues: List<SliderValueResponse>,
    val questionnaire: List<QuestionnaireBlockResponse>,
    val routes: List<BlockRouteResponse>,
    val stepTimes: List<StepTimeResponse>
)

// Lightweight: no description or photo, so the whole catalog fits on the map.
data class PoiMarkerResponse(
    val id: String,
    val displayName: String?,
    val category: PoiCategory,
    val latitude: Double,
    val longitude: Double,
    val popularityScore: Double,
    val visitDurationMinutes: Int?
)

data class PoiDetailResponse(
    val marker: PoiMarkerResponse,
    val description: String?,
    val photoUrl: String?,
    val photoAttribution: String?
)

data class TraceCandidateResponse(
    val poiId: String,
    val name: String?,
    val category: PoiCategory,
    val latitude: Double,
    val longitude: Double,
    val rank: Int,
    val score: Double,
    // Null: MMR discarded the candidate.
    val mmrOrder: Int?,
    // Null: the final route does not visit the candidate.
    val visitOrder: Int?,
    // Set for MMR-discarded candidates only.
    val nearestSelectedPoiId: String?,
    val nearestSelectedName: String?,
    val nearestSelectedSimilarity: Double?
)

// The stored profile vector is deliberately not part of the response (~15 KB, of
// no use to the UI).
data class RouteTraceResponse(
    val routeId: UUID,
    val participantId: UUID?,
    val blockPosition: Int?,
    val blockType: BlockType?,
    val profileType: UserProfileType,
    val rankingMethod: RankingMethod,
    val mmrLambda: Double,
    val mmrPoolSize: Int,
    val radiusMeters: Double,
    val generationMillis: Long?,
    val candidates: List<TraceCandidateResponse>,
    val route: GenerateRouteResponse
)

private fun Participant.toSummary() = ParticipantSummaryResponse(
    id = id,
    label = label,
    tokenStatus = tokenStatus,
    currentStep = currentStep,
    completedStepCount = completedSteps().size,
    totalStepCount = stepSequence().size,
    createdAt = createdAt,
    completedAt = completedAt
)

private fun SwipeWithPoi.toResponse(position: Int) = SwipeEntryResponse(
    position = position,
    poiId = swipe.poiId,
    poiName = poi?.displayName,
    category = poi?.category,
    photoUrl = poi?.photos?.firstOrNull()?.url,
    type = swipe.type,
    swipedAt = swipe.swipedAt
)

private fun List<QuestionnaireAnswer>.toBlocks(): List<QuestionnaireBlockResponse> =
    groupBy { it.blockPosition }.toSortedMap().map { (position, answers) ->
        QuestionnaireBlockResponse(
            blockPosition = position,
            blockType = answers.first().blockType,
            answers = answers.sortedBy { it.item.ordinal }.map { QuestionnaireAnswerResponse(it.item, it.value) },
            submittedAt = answers.maxOf { it.submittedAt }
        )
    }

private fun BlockRoute.toResponse() = BlockRouteResponse(
    blockPosition = result.blockPosition,
    blockType = result.blockType,
    profileType = route.profileType,
    radiusMeters = route.radiusMeters,
    transportMode = route.transportMode,
    durationMinutes = route.durationMinutes,
    generationMillis = route.trace?.generationMillis,
    route = route.toResponse()
)

private fun SliderValue.toResponse() = SliderValueResponse(category, value)

private fun StepTime.toResponse() = StepTimeResponse(
    step = step,
    completedAt = completedAt,
    durationSeconds = duration?.seconds
)

private fun ExplainedCandidate.toResponse(): TraceCandidateResponse {
    // TraceExplainer only keeps candidates with a location.
    val position = checkNotNull(poi.location).position
    return TraceCandidateResponse(
        poiId = poi.id,
        name = poi.displayName,
        category = poi.category,
        latitude = position.lat,
        longitude = position.lon,
        rank = rank,
        score = score,
        mmrOrder = mmrOrder,
        visitOrder = visitOrder,
        nearestSelectedPoiId = nearestSelected?.poi?.id,
        nearestSelectedName = nearestSelected?.poi?.displayName,
        nearestSelectedSimilarity = nearestSelected?.similarity
    )
}

private fun RouteTraceData.toResponse() = RouteTraceResponse(
    routeId = checkNotNull(route.id),
    participantId = result?.participantId,
    blockPosition = result?.blockPosition,
    blockType = result?.blockType,
    profileType = route.profileType,
    rankingMethod = trace.rankingMethod,
    mmrLambda = trace.mmrLambda,
    mmrPoolSize = trace.mmrPoolSize,
    radiusMeters = route.radiusMeters,
    generationMillis = trace.generationMillis,
    candidates = candidates.map { it.toResponse() },
    route = route.toResponse()
)

// A POI without a location can't be placed on a map.
private fun Poi.toMarker(): PoiMarkerResponse? {
    val position = location?.position ?: return null
    return PoiMarkerResponse(
        id = id,
        displayName = displayName,
        category = category,
        latitude = position.lat,
        longitude = position.lon,
        popularityScore = popularityScore,
        visitDurationMinutes = visitDurationMinutes
    )
}

// Read-only endpoints behind the admin secret (AdminSecretInterceptor), used by
// the admin UI in apps/web.
@RestController
class AdminController(
    private val adminQueryService: AdminQueryService
) {
    @GetMapping("/admin/api/participants")
    fun participants(): List<ParticipantSummaryResponse> =
        adminQueryService.participants().map { it.toSummary() }

    @GetMapping("/admin/api/participants/{id}")
    fun participant(@PathVariable id: UUID): ParticipantDetailResponse {
        val participant = adminQueryService.participant(id)
        return ParticipantDetailResponse(
            participant = participant.toSummary(),
            swipes = adminQueryService.swipes(participant).mapIndexed { index, swipe -> swipe.toResponse(index + 1) },
            sliderValues = adminQueryService.sliderValues(participant).map { it.toResponse() },
            questionnaire = adminQueryService.questionnaireAnswers(participant).toBlocks(),
            routes = adminQueryService.routes(participant).map { it.toResponse() },
            stepTimes = adminQueryService.stepTimes(participant).map { it.toResponse() }
        )
    }

    @GetMapping("/admin/api/routes/{routeId}/trace")
    fun routeTrace(@PathVariable routeId: UUID): RouteTraceResponse =
        adminQueryService.routeTrace(routeId).toResponse()

    @GetMapping("/admin/api/pois")
    fun pois(): List<PoiMarkerResponse> = adminQueryService.pois().mapNotNull { it.toMarker() }

    @GetMapping("/admin/api/pois/{id}")
    fun poi(@PathVariable id: String): PoiDetailResponse {
        val poi = adminQueryService.poi(id)
        val marker = poi?.toMarker() ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "poi $id not found")
        val leadPhoto = poi.photos.firstOrNull()
        return PoiDetailResponse(
            marker = marker,
            description = poi.description,
            photoUrl = leadPhoto?.url,
            photoAttribution = leadPhoto?.attribution
        )
    }
}
