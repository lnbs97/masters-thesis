package de.swipesight.research.backend.routing.infrastructure.osrm

import de.swipesight.research.backend.routing.domain.DistanceMatrix
import de.swipesight.research.backend.shared.TransportMode
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import java.net.URI

// One OSRM container per TransportMode (see infra/osrm). Each serves a single
// profile, so the "profile" path segment is only a label; the base URL decides.
@Component
class OsrmClient(
    @Value("\${osrm.base-url.car}") private val carBaseUrl: String,
    @Value("\${osrm.base-url.foot}") private val footBaseUrl: String,
    @Value("\${osrm.base-url.bicycle}") private val bicycleBaseUrl: String
) {
    private val restClient = RestClient.create()

    fun distanceMatrix(transportMode: TransportMode, locations: List<Pair<Double, Double>>): DistanceMatrix {
        require(locations.size >= 2) { "Need at least 2 locations to compute a distance matrix" }

        // lon,lat per OSRM convention, semicolon-separated - built manually
        // and passed as a pre-formed URI so ';' and ',' aren't percent-encoded.
        val coordinates = locations.joinToString(";") { (lat, lon) -> "$lon,$lat" }
        val uri = URI.create(
            "${baseUrlFor(transportMode)}/table/v1/${profileSegmentFor(transportMode)}/$coordinates?annotations=distance,duration"
        )

        val response = restClient.get()
            .uri(uri)
            .retrieve()
            .body(OsrmTableResponse::class.java)
            ?: error("OSRM table request returned no body")

        check(response.code == "Ok") { "OSRM table request failed: ${response.code}" }
        val distances = response.distances ?: error("OSRM table response missing distances")
        val durations = response.durations ?: error("OSRM table response missing durations")

        return DistanceMatrix(
            distancesMeters = distances.map { row -> row.map { it ?: error("Unreachable location in OSRM distance matrix") } },
            durationsSeconds = durations.map { row -> row.map { it ?: error("Unreachable location in OSRM duration matrix") } }
        )
    }

    // Called once per leg, so OSRM returns one encoded polyline per leg.
    fun routeGeometry(transportMode: TransportMode, from: Pair<Double, Double>, to: Pair<Double, Double>): String {
        val coordinates = listOf(from, to).joinToString(";") { (lat, lon) -> "$lon,$lat" }
        val uri = URI.create(
            "${baseUrlFor(transportMode)}/route/v1/${profileSegmentFor(transportMode)}/$coordinates?overview=full&geometries=polyline"
        )

        val response = restClient.get()
            .uri(uri)
            .retrieve()
            .body(OsrmRouteResponse::class.java)
            ?: error("OSRM route request returned no body")

        check(response.code == "Ok") { "OSRM route request failed: ${response.code}" }
        val route = response.routes?.firstOrNull() ?: error("OSRM route response has no routes")
        return route.geometry ?: error("OSRM route response missing geometry")
    }

    private fun baseUrlFor(transportMode: TransportMode): String = when (transportMode) {
        TransportMode.CAR -> carBaseUrl
        TransportMode.FOOT -> footBaseUrl
        TransportMode.BICYCLE -> bicycleBaseUrl
    }

    private fun profileSegmentFor(transportMode: TransportMode): String = when (transportMode) {
        TransportMode.CAR -> "driving"
        TransportMode.FOOT -> "foot"
        TransportMode.BICYCLE -> "bike"
    }
}

private data class OsrmTableResponse(
    val code: String,
    val distances: List<List<Double?>>?,
    val durations: List<List<Double?>>?
)

private data class OsrmRouteResponse(
    val code: String,
    val routes: List<OsrmRoute>?
)

private data class OsrmRoute(
    val geometry: String?
)
