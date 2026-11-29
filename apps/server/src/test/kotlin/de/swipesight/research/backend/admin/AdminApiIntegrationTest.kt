package de.swipesight.research.backend.admin

import de.swipesight.research.backend.research.domain.BlockType
import de.swipesight.research.backend.research.domain.Participant
import de.swipesight.research.backend.research.domain.ParticipantRepository
import de.swipesight.research.backend.research.domain.QuestionnaireAnswer
import de.swipesight.research.backend.research.domain.QuestionnaireAnswerRepository
import de.swipesight.research.backend.research.domain.QuestionnaireItem
import de.swipesight.research.backend.research.domain.RouteResult
import de.swipesight.research.backend.research.domain.RouteResultRepository
import de.swipesight.research.backend.research.domain.StepCompletion
import de.swipesight.research.backend.research.domain.StepCompletionRepository
import de.swipesight.research.backend.research.domain.StudyStep
import de.swipesight.research.backend.research.domain.TokenStatus
import de.swipesight.research.backend.routing.domain.Leg
import de.swipesight.research.backend.routing.domain.Location
import de.swipesight.research.backend.routing.domain.Route
import de.swipesight.research.backend.routing.domain.Waypoint
import de.swipesight.research.backend.shared.TransportMode
import de.swipesight.research.backend.shared.TripConfiguration
import de.swipesight.research.backend.shared.UserProfileType
import de.swipesight.research.backend.tripplanning.domain.GeneratedRouteRepository
import de.swipesight.research.backend.tripplanning.domain.RankingMethod
import de.swipesight.research.backend.tripplanning.domain.RecommendationTrace
import de.swipesight.research.backend.tripplanning.domain.TracedCandidate
import de.swipesight.research.backend.tripplanning.domain.toGeneratedRoute
import de.swipesight.research.backend.userprofiling.domain.Swipe
import de.swipesight.research.backend.userprofiling.domain.SwipeRepository
import de.swipesight.research.backend.userprofiling.domain.SwipeType
import org.junit.jupiter.api.Test
import de.swipesight.research.backend.shared.CategoryVector
import de.swipesight.research.backend.userprofiling.domain.SliderProfile
import de.swipesight.research.backend.userprofiling.domain.SliderProfileRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminApiIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var participantRepository: ParticipantRepository

    @Autowired
    private lateinit var questionnaireAnswerRepository: QuestionnaireAnswerRepository

    @Autowired
    private lateinit var routeResultRepository: RouteResultRepository

    @Autowired
    private lateinit var generatedRouteRepository: GeneratedRouteRepository
    @Autowired
    private lateinit var stepCompletionRepository: StepCompletionRepository
    @Autowired
    private lateinit var sliderProfileRepository: SliderProfileRepository

    @Autowired
    private lateinit var swipeRepository: SwipeRepository

    private val secret = "local-dev-secret"

    private fun seedParticipant(label: String? = "pilot", createdAt: Instant = Instant.now()): Participant = participantRepository.save(
        Participant(
            id = UUID.randomUUID(),
            inviteToken = UUID.randomUUID().toString(),
            tokenStatus = TokenStatus.USED,
            currentStep = StudyStep.BLOCK_1_ROUTE,
            label = label,
            expiresAt = Instant.now().plusSeconds(3600),
            createdAt = createdAt
        )
    )

    @Test
    fun `admin endpoints reject a missing or wrong secret`() {
        mockMvc.perform(get("/admin/api/participants")).andExpect(status().isForbidden)
        mockMvc.perform(get("/admin/api/participants").header("X-Admin-Secret", "wrong"))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `a rejected admin request still carries CORS headers so the browser can read the 403`() {
        mockMvc.perform(
            get("/admin/api/participants")
                .header("Origin", "http://localhost:5173")
                .header("X-Admin-Secret", "wrong")
        )
            .andExpect(status().isForbidden)
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
    }

    @Test
    fun `the CORS preflight for the secret header is allowed without the secret`() {
        mockMvc.perform(
            options("/admin/api/participants")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "X-Admin-Secret")
        ).andExpect(status().isOk)
    }

    @Test
    fun `the participant list includes progress`() {
        val participant = seedParticipant(label = "list-test")

        mockMvc.perform(get("/admin/api/participants").header("X-Admin-Secret", secret))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[?(@.id == '${participant.id}')].label").value("list-test"))
    }

    @Test
    fun `the participant list shows the newest participant first`() {
        val now = Instant.now()
        seedParticipant(label = "older", createdAt = now.plusSeconds(3600))
        seedParticipant(label = "newest", createdAt = now.plusSeconds(7200))

        mockMvc.perform(get("/admin/api/participants").header("X-Admin-Secret", secret))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].label").value("newest"))
            .andExpect(jsonPath("$[1].label").value("older"))
    }

    @Test
    fun `an unknown participant is a 404`() {
        mockMvc.perform(get("/admin/api/participants/{id}", UUID.randomUUID()).header("X-Admin-Secret", secret))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("PARTICIPANT_NOT_FOUND"))
    }

    @Test
    fun `the participant detail joins swipes, questionnaire and the shown route`() {
        val participant = seedParticipant()
        val userId = participant.id.toString()
        swipeRepository.save(Swipe(userId = userId, poiId = "Q-not-in-catalog", type = SwipeType.LIKE))
        QuestionnaireItem.entries.forEach {
            questionnaireAnswerRepository.save(
                QuestionnaireAnswer(
                    participantId = participant.id,
                    blockPosition = 1,
                    blockType = BlockType.BASELINE,
                    item = it,
                    value = 4
                )
            )
        }
        val route = generatedRouteRepository.save(
            Route(
                waypoints = listOf(
                    Waypoint("Rheinturm", null, null, 51.2185, 6.7396, Instant.now(), 20)
                ),
                legs = listOf(Leg(null, 0, 500.0, 7, "encoded")),
                startLocation = Location(51.22, 6.79),
                endLocation = Location(51.22, 6.79),
                startTime = Instant.now(),
                finishTime = Instant.now().plusSeconds(1800),
                actualDurationMinutes = 30,
                totalDistanceMeters = 1000.0
            ).toGeneratedRoute(
                userId,
                UserProfileType.BASELINE,
                TripConfiguration(51.22, 6.79, 5000.0, TransportMode.FOOT, 240)
            )
        )
        routeResultRepository.save(
            RouteResult(
                participantId = participant.id,
                blockPosition = 1,
                blockType = BlockType.BASELINE,
                routeId = checkNotNull(route.id)
            )
        )

        mockMvc.perform(get("/admin/api/participants/{id}", participant.id).header("X-Admin-Secret", secret))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.swipes[0].poiId").value("Q-not-in-catalog"))
            .andExpect(jsonPath("$.swipes[0].poiName").doesNotExist())
            .andExpect(jsonPath("$.swipes[0].type").value("LIKE"))
            .andExpect(jsonPath("$.questionnaire[0].blockType").value("BASELINE"))
            .andExpect(jsonPath("$.questionnaire[0].answers.length()").value(7))
            .andExpect(jsonPath("$.routes[0].route.waypoints[0].name").value("Rheinturm"))
            .andExpect(jsonPath("$.routes[0].durationMinutes").value(240))
    }

    private fun saveRoute(trace: RecommendationTrace?) = generatedRouteRepository.save(
        Route(
            waypoints = listOf(Waypoint("Rheinturm", null, null, 51.2185, 6.7396, Instant.now(), 20)),
            legs = listOf(Leg(null, 0, 500.0, 7, "encoded")),
            startLocation = Location(51.22, 6.79),
            endLocation = Location(51.22, 6.79),
            startTime = Instant.now(),
            finishTime = Instant.now().plusSeconds(1800),
            actualDurationMinutes = 30,
            totalDistanceMeters = 1000.0
        ).toGeneratedRoute(
            "participant-1",
            UserProfileType.SWIPE,
            TripConfiguration(51.22, 6.79, 5000.0, TransportMode.FOOT, 240),
            trace
        )
    )

    @Test
    fun `an unknown route has no trace to show`() {
        mockMvc.perform(get("/admin/api/routes/{id}/trace", UUID.randomUUID()).header("X-Admin-Secret", secret))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("ROUTE_NOT_FOUND"))
    }

    @Test
    fun `a route generated before trace storage answers NO_TRACE`() {
        val route = saveRoute(trace = null)

        mockMvc.perform(get("/admin/api/routes/{id}/trace", route.id).header("X-Admin-Secret", secret))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("NO_TRACE"))
    }

    @Test
    fun `the participant detail shows the slider values by category, empty before they are saved`() {
        val participant = seedParticipant()

        mockMvc.perform(get("/admin/api/participants/{id}", participant.id).header("X-Admin-Secret", secret))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.sliderValues.length()").value(0))

        sliderProfileRepository.save(
            SliderProfile(
                userId = participant.id.toString(),
                categoryVector = CategoryVector(floatArrayOf(1f, 0f, 0.5f, 0f, 0f, 0f, 0f, 0.25f))
            )
        )

        mockMvc.perform(get("/admin/api/participants/{id}", participant.id).header("X-Admin-Secret", secret))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.sliderValues.length()").value(8))
            .andExpect(jsonPath("$.sliderValues[0].category").value("NATURE"))
            .andExpect(jsonPath("$.sliderValues[0].value").value(1.0))
            .andExpect(jsonPath("$.sliderValues[2].category").value("HISTORY"))
            .andExpect(jsonPath("$.sliderValues[2].value").value(0.5))
            .andExpect(jsonPath("$.sliderValues[7].category").value("URBAN_LIFE"))
    }

    @Test
    fun `the participant detail shows how long each step took, in protocol order`() {
        val participant = seedParticipant()
        val start = Instant.parse("2026-11-10T10:00:00Z")
        // Saved out of order on purpose.
        stepCompletionRepository.save(
            StepCompletion(participantId = participant.id, step = StudyStep.BLOCK_1_ROUTE, completedAt = start.plusSeconds(90))
        )
        stepCompletionRepository.save(
            StepCompletion(participantId = participant.id, step = StudyStep.WELCOME, completedAt = start)
        )

        mockMvc.perform(get("/admin/api/participants/{id}", participant.id).header("X-Admin-Secret", secret))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.stepTimes[0].step").value("WELCOME"))
            .andExpect(jsonPath("$.stepTimes[0].durationSeconds").doesNotExist())
            .andExpect(jsonPath("$.stepTimes[1].step").value("BLOCK_1_ROUTE"))
            .andExpect(jsonPath("$.stepTimes[1].durationSeconds").value(90))
    }

    @Test
    fun `the trace response carries the parameters and route but not the profile vector`() {
        val route = saveRoute(
            RecommendationTrace(
                rankingMethod = RankingMethod.COSINE_SIMILARITY,
                profileVector = List(1024) { 0.5f },
                mmrLambda = 0.7,
                mmrPoolSize = 50,
                // Not in the test catalog: skipped by the explainer.
                candidates = listOf(TracedCandidate("Q-not-in-catalog", 0.9)),
                mmrSelectedPoiIds = listOf("Q-not-in-catalog"),
                visitedPoiIds = emptyList(),
                generationMillis = 5230
            )
        )

        mockMvc.perform(get("/admin/api/routes/{id}/trace", route.id).header("X-Admin-Secret", secret))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.rankingMethod").value("COSINE_SIMILARITY"))
            .andExpect(jsonPath("$.generationMillis").value(5230))
            .andExpect(jsonPath("$.mmrLambda").value(0.7))
            .andExpect(jsonPath("$.mmrPoolSize").value(50))
            .andExpect(jsonPath("$.profileVector").doesNotExist())
            .andExpect(jsonPath("$.route.waypoints[0].name").value("Rheinturm"))
    }
}
