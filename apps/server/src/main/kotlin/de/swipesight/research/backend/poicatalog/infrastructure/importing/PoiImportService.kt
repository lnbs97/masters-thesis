package de.swipesight.research.backend.poicatalog.infrastructure.importing

import de.swipesight.research.backend.poicatalog.domain.Photo
import de.swipesight.research.backend.poicatalog.domain.Poi
import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import de.swipesight.research.backend.poicatalog.domain.PoiRepository
import de.swipesight.research.backend.shared.CategoryVector
import de.swipesight.research.backend.shared.ItemEmbedding
import org.geolatte.geom.G2D
import org.geolatte.geom.Point
import org.geolatte.geom.builder.DSL
import org.geolatte.geom.crs.CoordinateReferenceSystems
import org.locationtech.jts.io.WKBReader
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// Raw read-side records, private to this package - never leave `importing`,
// never touched by the rest of the domain.
private data class RawPoi(
    val wikidata: String,
    val name: String?,
    val displayName: String?,
    val topCategory: String?,
    val popularityScore: Double?,
    val visitDurationMinutes: Int?,
    val extractText: String?,
    val locationWkb: ByteArray,
    val nature: Double?, val art: Double?, val history: Double?,
    val architecture: Double?, val religion: Double?, val leisure: Double?,
    val gastronomy: Double?, val urbanLife: Double?
)

private data class RawImage(val wikidataId: String, val rank: Int, val hotlinkUrl: String, val author: String?)

@Service
class PoiImportService(
    private val jdbc: NamedParameterJdbcTemplate,
    private val poiRepository: PoiRepository
) {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val wkbReader = WKBReader()

    @Transactional
    fun importAll(): ImportResult {
        val embeddingsByWikidataId = readItemEmbeddings()
        val imagesByWikidataId = readImages().groupBy { it.wikidataId }

        var imported = 0
        var skipped = 0

        readRawPois().forEach { raw ->
            val embedding = embeddingsByWikidataId[raw.wikidata]
            if (embedding == null) {
                skipped++
                logger.debug("Skipping {} - no item embedding", raw.wikidata)
                return@forEach
            }

            val poi = Poi(
                id = raw.wikidata,
                displayName = raw.displayName,
                category = mapCategory(raw.topCategory),
                location = parseLocation(raw.locationWkb),
                popularityScore = raw.popularityScore ?: 0.0,
                itemEmbedding = ItemEmbedding(embedding),
                categoryVector = CategoryVector(
                    listOf(
                        raw.nature, raw.art, raw.history, raw.architecture, raw.religion,
                        raw.leisure, raw.gastronomy, raw.urbanLife
                    ).map { (it ?: 0.0).toFloat() }.toFloatArray()
                ),
                photos = (imagesByWikidataId[raw.wikidata] ?: emptyList())
                    .sortedBy { it.rank }
                    .map { Photo(url = it.hotlinkUrl, attribution = it.author) }
                    .toMutableList(),
                description = raw.extractText,
                visitDurationMinutes = raw.visitDurationMinutes
            )
            poiRepository.save(poi)
            imported++
        }

        logger.info("Import finished: {} imported, {} skipped", imported, skipped)
        return ImportResult(imported, skipped)
    }

    private fun mapCategory(topCategory: String?): PoiCategory =
        PoiCategory.valueOf(
            topCategory?.uppercase()
                ?: error("POI has no top_category")
        )

    // geom comes back as WKB bytes over JDBC; JTS's WKBReader parses it into
    // a generic Geometry, which we narrow to a geolatte Point via its coordinate.
    private fun parseLocation(wkb: ByteArray): Point<G2D> {
        val jtsPoint = wkbReader.read(wkb) as org.locationtech.jts.geom.Point
        return DSL.point(
            CoordinateReferenceSystems.WGS84,
            DSL.g(jtsPoint.x, jtsPoint.y)
        )
    }

    private fun readRawPois(): List<RawPoi> = jdbc.query(
        """select wikidata, name, display_name, top_category, popularity_score, visit_duration_minutes,
                  extract_text,
                  st_asbinary(geom) as geom_wkb,
                  nature, art, history, architecture, religion, leisure, gastronomy, urban_life
           from import.poi_raw""",
        emptyMap<String, Any>()
    ) { rs, _ ->
        RawPoi(
            wikidata = rs.getString("wikidata"), name = rs.getString("name"), displayName = rs.getString("display_name"),
            topCategory = rs.getString("top_category"), popularityScore = rs.getObject("popularity_score") as? Double,
            visitDurationMinutes = rs.getObject("visit_duration_minutes") as? Int,
            extractText = rs.getString("extract_text"),
            locationWkb = rs.getBytes("geom_wkb"),
            nature = rs.getObject("nature") as? Double, art = rs.getObject("art") as? Double,
            history = rs.getObject("history") as? Double, architecture = rs.getObject("architecture") as? Double,
            religion = rs.getObject("religion") as? Double, leisure = rs.getObject("leisure") as? Double,
            gastronomy = rs.getObject("gastronomy") as? Double, urbanLife = rs.getObject("urban_life") as? Double
        )
    }

    // pgvector's text output looks like "[0.1,0.2,...]" - parsed manually here
    // to avoid pulling in com.pgvector just for this one read, since the
    // domain model itself uses Hibernate's native vector module instead.
    private fun readItemEmbeddings(): Map<String, FloatArray> = jdbc.query(
        "select wikidata_id, embedding::text as embedding_text from import.item_embedding",
        emptyMap<String, Any>()
    ) { rs, _ ->
        rs.getString("wikidata_id") to rs.getString("embedding_text")
            .trim('[', ']').split(",").map { it.trim().toFloat() }.toFloatArray()
    }.toMap()

    private fun readImages(): List<RawImage> = jdbc.query(
        "select wikidata_id, rank, hotlink_url, author from import.poi_image",
        emptyMap<String, Any>()
    ) { rs, _ -> RawImage(rs.getString("wikidata_id"), rs.getInt("rank"), rs.getString("hotlink_url"), rs.getString("author")) }
}

data class ImportResult(val imported: Int, val skipped: Int)