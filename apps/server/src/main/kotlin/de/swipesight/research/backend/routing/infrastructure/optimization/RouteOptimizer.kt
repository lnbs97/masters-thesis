package de.swipesight.research.backend.routing.infrastructure.optimization

import com.google.ortools.Loader
import com.google.ortools.constraintsolver.FirstSolutionStrategy
import com.google.ortools.constraintsolver.LocalSearchMetaheuristic
import com.google.ortools.constraintsolver.RoutingIndexManager
import com.google.ortools.constraintsolver.RoutingModel
import com.google.ortools.constraintsolver.main
import com.google.protobuf.Duration as ProtoDuration
import de.swipesight.research.backend.routing.domain.DistanceMatrix
import org.springframework.stereotype.Component

private const val DEPOT = 0
private const val SOLVE_TIME_LIMIT_SECONDS = 5L

// Node indices of a solved circular route, starting with DEPOT (0), without
// the return leg (RoutingService adds it).
data class RouteSolution(val visitedNodes: List<Int>)

@Component
class RouteOptimizer {
    init {
        Loader.loadNativeLibraries()
    }

    // Orienteering problem as a circular route from DEPOT: every candidate is
    // optional (AddDisjunction), skipping one costs its scaled score, and the
    // full loop must fit into maxTotalDurationSeconds.
    fun solve(
        distanceMatrix: DistanceMatrix,
        visitDurationsSeconds: List<Long>,
        scores: List<Double>,
        maxTotalDurationSeconds: Long,
        scoreScale: Long = 100_000L
    ): RouteSolution {
        val nodeCount = distanceMatrix.durationsSeconds.size
        val manager = RoutingIndexManager(nodeCount, 1, DEPOT)
        val routing = RoutingModel(manager)

        val timeCallbackIndex = routing.registerTransitCallback { fromIndex: Long, toIndex: Long ->
            val from = manager.indexToNode(fromIndex)
            val to = manager.indexToNode(toIndex)
            distanceMatrix.durationsSeconds[from][to].toLong() + visitDurationsSeconds[to]
        }
        routing.setArcCostEvaluatorOfAllVehicles(timeCallbackIndex)
        routing.addDimension(timeCallbackIndex, 0, maxTotalDurationSeconds, true, "Time")

        for (node in 1 until nodeCount) {
            val penalty = (scores[node] * scoreScale).toLong().coerceAtLeast(0)
            routing.addDisjunction(longArrayOf(manager.nodeToIndex(node)), penalty)
        }

        val searchParameters = main.defaultRoutingSearchParameters().toBuilder()
            .setFirstSolutionStrategy(FirstSolutionStrategy.Value.PATH_CHEAPEST_ARC)
            .setLocalSearchMetaheuristic(LocalSearchMetaheuristic.Value.GUIDED_LOCAL_SEARCH)
            .setTimeLimit(ProtoDuration.newBuilder().setSeconds(SOLVE_TIME_LIMIT_SECONDS).build())
            .build()

        val solution = routing.solveWithParameters(searchParameters)
            ?: error("OR-Tools found no feasible route")

        val visitedNodes = mutableListOf<Int>()
        var index = routing.start(0)
        while (!routing.isEnd(index)) {
            visitedNodes += manager.indexToNode(index)
            index = solution.value(routing.nextVar(index))
        }
        return RouteSolution(visitedNodes)
    }
}
