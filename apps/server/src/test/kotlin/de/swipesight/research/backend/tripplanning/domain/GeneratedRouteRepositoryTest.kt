package de.swipesight.research.backend.tripplanning.domain

import de.swipesight.research.backend.routing.domain.Leg
import de.swipesight.research.backend.routing.domain.Location
import de.swipesight.research.backend.routing.domain.Route
import de.swipesight.research.backend.routing.domain.Waypoint
import de.swipesight.research.backend.shared.TransportMode
import de.swipesight.research.backend.shared.TripConfiguration
import de.swipesight.research.backend.shared.UserProfileType
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@SpringBootTest
@Transactional
class GeneratedRouteRepositoryTest {

    @Autowired
    private lateinit var generatedRouteRepository: GeneratedRouteRepository

    @Autowired
    private lateinit var entityManager: EntityManager

    // Regression test: the waypoints/legs JSON columns must round-trip through
    // Hibernate's JSON format mapper, which resolves a plain Jackson
    // ObjectMapper without Kotlin's module registered - a data class alone
    // isn't enough for it to deserialize (see WaypointJson/LegJson).
    @Test
    fun `a saved route's waypoints and legs survive a real read-back`() {
        val route = Route(
            waypoints = listOf(
                Waypoint(
                    name = "Brandenburger Tor",
                    photoUrl = "https://example.org/photo.jpg",
                    description = "Berlins bekanntestes Wahrzeichen",
                    latitude = 52.5163,
                    longitude = 13.3777,
                    estimatedArrival = Instant.parse("2026-09-20T10:00:00Z"),
                    visitDurationMinutes = 20
                )
            ),
            legs = listOf(
                Leg(
                    fromWaypointIndex = null,
                    toWaypointIndex = 0,
                    distanceMeters = 500.0,
                    travelDurationMinutes = 7,
                    geometry = "encodedPolyline"
                )
            ),
            startLocation = Location(52.52, 13.405),
            endLocation = Location(52.52, 13.405),
            startTime = Instant.parse("2026-09-20T09:50:00Z"),
            finishTime = Instant.parse("2026-09-20T10:20:00Z"),
            actualDurationMinutes = 30,
            totalDistanceMeters = 1000.0
        )
        val tripConfiguration = TripConfiguration(52.52, 13.405, 2000.0, TransportMode.FOOT, 120)

        val trace = RecommendationTrace(
            rankingMethod = RankingMethod.POPULARITY,
            profileVector = null,
            mmrLambda = 0.7,
            mmrPoolSize = 50,
            candidates = listOf(TracedCandidate("Q1", 1.0)),
            mmrSelectedPoiIds = listOf("Q1"),
            visitedPoiIds = listOf("Q1")
        )

        val saved = generatedRouteRepository.save(
            route.toGeneratedRoute("participant-1", UserProfileType.BASELINE, tripConfiguration, trace)
        )
        entityManager.flush()
        entityManager.clear()

        val reloaded = generatedRouteRepository.findById(checkNotNull(saved.id)).orElseThrow()
        check(reloaded.waypoints.single().name == "Brandenburger Tor")
        check(reloaded.legs.single().distanceMeters == 500.0)
        check(reloaded.trace == trace)
    }
}
