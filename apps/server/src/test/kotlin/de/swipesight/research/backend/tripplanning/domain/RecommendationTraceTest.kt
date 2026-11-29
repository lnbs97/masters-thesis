package de.swipesight.research.backend.tripplanning.domain

import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import kotlin.test.Test
import kotlin.test.assertEquals

class RecommendationTraceTest {
    private val jsonMapper = JsonMapper.builder().addModule(KotlinModule.Builder().build()).build()

    @Test
    fun `a trace survives a JSON round trip`() {
        val trace = RecommendationTrace(
            rankingMethod = RankingMethod.COSINE_SIMILARITY,
            profileVector = listOf(0.25f, -0.5f, 1.0f),
            mmrLambda = 0.7,
            mmrPoolSize = 50,
            candidates = listOf(TracedCandidate("Q1", 0.9), TracedCandidate("Q2", 0.4)),
            mmrSelectedPoiIds = listOf("Q1", "Q2"),
            visitedPoiIds = listOf("Q2"),
            generationMillis = 5230
        )

        val restored = jsonMapper.readValue(jsonMapper.writeValueAsString(trace), RecommendationTrace::class.java)

        assertEquals(trace, restored)
    }

    @Test
    fun `a trace stored before generationMillis existed can still be read`() {
        val json = """
            {"rankingMethod":"POPULARITY","profileVector":null,"mmrLambda":0.7,"mmrPoolSize":50,
             "candidates":[],"mmrSelectedPoiIds":[],"visitedPoiIds":[]}
        """

        val restored = jsonMapper.readValue(json, RecommendationTrace::class.java)

        assertEquals(null, restored.generationMillis)
    }

    @Test
    fun `a baseline trace has no profile vector`() {
        val trace = RecommendationTrace(
            rankingMethod = RankingMethod.POPULARITY,
            profileVector = null,
            mmrLambda = 0.7,
            mmrPoolSize = 50,
            candidates = emptyList(),
            mmrSelectedPoiIds = emptyList(),
            visitedPoiIds = emptyList()
        )

        val restored = jsonMapper.readValue(jsonMapper.writeValueAsString(trace), RecommendationTrace::class.java)

        assertEquals(null, restored.profileVector)
    }
}
