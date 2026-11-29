package de.swipesight.research.backend.routing.infrastructure.optimization

import de.swipesight.research.backend.routing.domain.DistanceMatrix
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class RouteOptimizerTest {

    @Test
    fun `skips a low-score candidate that would blow the time budget of a circular route`() {
        // 0 = depot, 1 = A (high score), 2 = B (low score), 3 = C (high score).
        // Asymmetric, so that the two directions of the loop cost differently.
        val durations = listOf(
            listOf(0.0, 500.0, 1000.0, 1900.0),
            listOf(700.0, 0.0, 500.0, 1000.0),
            listOf(1000.0, 500.0, 0.0, 500.0),
            listOf(1700.0, 1000.0, 500.0, 0.0)
        )
        val distanceMatrix = DistanceMatrix(distancesMeters = durations, durationsSeconds = durations)
        val visitDurationsSeconds = listOf(0L, 1800L, 1800L, 1800L)
        val scores = listOf(0.0, 0.9, 0.1, 0.9)

        // depot -> A -> C -> depot costs exactly 6800, the reverse loop 7200.
        val solution = RouteOptimizer().solve(
            distanceMatrix = distanceMatrix,
            visitDurationsSeconds = visitDurationsSeconds,
            scores = scores,
            maxTotalDurationSeconds = 6800
        )

        assertEquals(listOf(0, 1, 3), solution.visitedNodes)
    }

    // 0 = depot, 1 = A (score 1.0), 2 = B (score 0.2). B is a detour from A:
    // visiting both costs 2200s, only A 900s. The 3000s budget fits both, so
    // only the trade-off decides.
    private val weakDetourDistanceMatrix = DistanceMatrix(
        distancesMeters = listOf(
            listOf(0.0, 300.0, 300.0),
            listOf(300.0, 0.0, 1000.0),
            listOf(300.0, 1000.0, 0.0)
        ),
        durationsSeconds = listOf(
            listOf(0.0, 300.0, 300.0),
            listOf(300.0, 0.0, 1000.0),
            listOf(300.0, 1000.0, 0.0)
        )
    )
    private val weakDetourVisitDurationsSeconds = listOf(0L, 300L, 300L)
    private val weakDetourScores = listOf(0.0, 1.0, 0.2)

    @Test
    fun `a realistic scoreScale skips a weak candidate whose detour costs more than it's worth`() {
        // RoutingService derives scoreScale from the trip's own time budget
        // (maxDuration / 8) rather than relying on the 100_000 default.
        val solution = RouteOptimizer().solve(
            distanceMatrix = weakDetourDistanceMatrix,
            visitDurationsSeconds = weakDetourVisitDurationsSeconds,
            scores = weakDetourScores,
            maxTotalDurationSeconds = 3000,
            scoreScale = 1500
        )

        assertEquals(listOf(0, 1), solution.visitedNodes)
    }

    @Test
    fun `the old flat 100_000 scoreScale visits the weak candidate anyway - the bug this fixes`() {
        // With the 100_000 default, B's skip penalty (20_000) exceeds any
        // detour. The matrix is symmetric, so only the visited set is asserted.
        val solution = RouteOptimizer().solve(
            distanceMatrix = weakDetourDistanceMatrix,
            visitDurationsSeconds = weakDetourVisitDurationsSeconds,
            scores = weakDetourScores,
            maxTotalDurationSeconds = 3000
        )

        assertEquals(setOf(0, 1, 2), solution.visitedNodes.toSet())
    }
}
