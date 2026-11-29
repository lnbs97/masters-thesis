package de.swipesight.research.backend.poicatalog.domain

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

// The radius query itself stays in PostGIS - no in-application distance
// calculation or lat/lon filtering needed.
interface PoiRepository : JpaRepository<Poi, String> {

    @Query(
        value = """
            select * from poi_catalog.poi
            where st_dwithin(
                location,
                st_setsrid(st_makepoint(:lon, :lat), 4326)::geography,
                :radiusMeters
            )
        """,
        nativeQuery = true
    )
    fun findWithinRadius(lat: Double, lon: Double, radiusMeters: Double): List<Poi>
}