package de.swipesight.research.backend.research

import de.swipesight.research.backend.research.domain.BlockType
import de.swipesight.research.backend.research.domain.Participant
import de.swipesight.research.backend.research.domain.ParticipantRepository
import de.swipesight.research.backend.research.domain.QuestionnaireAnswerRepository
import de.swipesight.research.backend.research.domain.QuestionnaireItem
import de.swipesight.research.backend.research.domain.RouteResultRepository
import de.swipesight.research.backend.research.domain.StepCompletionRepository
import de.swipesight.research.backend.research.domain.StudyStep
import de.swipesight.research.backend.research.domain.TokenStatus
import de.swipesight.research.backend.security.SessionAttributes
import jakarta.servlet.ServletException
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpSession
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ResearchFlowIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var participantRepository: ParticipantRepository

    @Autowired
    private lateinit var questionnaireAnswerRepository: QuestionnaireAnswerRepository

    @Autowired
    private lateinit var routeResultRepository: RouteResultRepository

    @Autowired
    private lateinit var stepCompletionRepository: StepCompletionRepository

    private fun seedParticipant(
        status: TokenStatus = TokenStatus.ISSUED,
        expiresAt: Instant = Instant.now().plusSeconds(3600)
    ): Participant = participantRepository.save(
        Participant(
            id = UUID.randomUUID(),
            inviteToken = UUID.randomUUID().toString(),
            tokenStatus = status,
            currentStep = StudyStep.WELCOME,
            expiresAt = expiresAt,
            createdAt = Instant.now()
        )
    )

    @Test
    fun `redeeming an invite starts a session, consumes the token and returns WELCOME`() {
        val participant = seedParticipant()
        val session = MockHttpSession()

        mockMvc.perform(post("/invite/{token}", participant.inviteToken).session(session))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.currentStep").value("WELCOME"))

        assertTokenStatus(participant.inviteToken, TokenStatus.USED)
    }

    @Test
    fun `a token cannot be redeemed twice`() {
        val participant = seedParticipant(status = TokenStatus.USED)

        mockMvc.perform(post("/invite/{token}", participant.inviteToken).session(MockHttpSession()))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.error").value("ALREADY_USED"))
    }

    @Test
    fun `an expired token is rejected`() {
        val participant = seedParticipant(expiresAt = Instant.now().minusSeconds(60))

        mockMvc.perform(post("/invite/{token}", participant.inviteToken).session(MockHttpSession()))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.error").value("EXPIRED"))

        assertTokenStatus(participant.inviteToken, TokenStatus.EXPIRED)
    }

    @Test
    fun `an unknown token is a 404`() {
        mockMvc.perform(post("/invite/{token}", UUID.randomUUID().toString()).session(MockHttpSession()))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("NOT_FOUND"))
    }

    @Test
    fun `progress requires an active session`() {
        mockMvc.perform(get("/api/research/progress"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `progress returns the current step`() {
        val participant = seedParticipant()
        val session = redeem(participant.inviteToken)

        mockMvc.perform(get("/api/research/progress").session(session))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.currentStep").value("WELCOME"))
            .andExpect(jsonPath("$.completedSteps").isEmpty)
    }

    @Test
    fun `advancing the wrong step is a 409 and advancing the current step moves on`() {
        // BASELINE first -> after WELCOME the next step is the block-1 route.
        val participant = seedParticipant()
        val session = redeem(participant.inviteToken)

        mockMvc.perform(
            post("/api/research/progress/advance").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"completedStep":"BLOCK_1_ROUTE"}""")
        ).andExpect(status().isConflict)

        mockMvc.perform(
            post("/api/research/progress/advance").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"completedStep":"WELCOME"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.currentStep").value("BLOCK_1_ROUTE"))
            .andExpect(jsonPath("$.completedSteps[0]").value("WELCOME"))
    }

    @Test
    fun `advancing records the completed step, a rejected step records nothing`() {
        val participant = seedParticipant()
        val session = redeem(participant.inviteToken)

        mockMvc.perform(
            post("/api/research/progress/advance").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"completedStep":"BLOCK_1_ROUTE"}""")
        ).andExpect(status().isConflict)
        assertEquals(emptyList(), stepCompletionRepository.findByParticipantId(participant.id))

        mockMvc.perform(
            post("/api/research/progress/advance").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"completedStep":"WELCOME"}""")
        ).andExpect(status().isOk)

        assertEquals(
            listOf(StudyStep.WELCOME),
            stepCompletionRepository.findByParticipantId(participant.id).map { it.step }
        )
    }

    @Test
    fun `advancing a route step with a routeId links the shown route to that block`() {
        val participant = seedParticipant()
        val session = redeem(participant.inviteToken)
        advanceTo(session, StudyStep.WELCOME)
        val routeId = UUID.randomUUID()

        mockMvc.perform(
            post("/api/research/progress/advance").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"completedStep":"BLOCK_1_ROUTE","routeId":"$routeId"}""")
        ).andExpect(status().isOk)

        val saved = routeResultRepository.findAll().single { it.participantId == participant.id }
        check(saved.blockPosition == 1 && saved.blockType == BlockType.BASELINE && saved.routeId == routeId) {
            "unexpected route result: $saved"
        }
    }

    @Test
    fun `submitting the questionnaire saves all 7 answers for the current block`() {
        val participant = seedParticipant()
        val session = redeem(participant.inviteToken)
        advanceTo(session, StudyStep.WELCOME, StudyStep.BLOCK_1_ROUTE)

        mockMvc.perform(
            post("/api/research/questionnaire").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(questionnaireBody())
        ).andExpect(status().isOk)

        val saved = questionnaireAnswerRepository.findAll().filter { it.participantId == participant.id }
        check(saved.size == 7) { "expected 7 saved answers, got ${saved.size}" }
        check(saved.all { it.blockPosition == 1 && it.blockType == BlockType.BASELINE })
    }

    @Test
    fun `resubmitting the questionnaire for the same block replaces the previous answers`() {
        val participant = seedParticipant()
        val session = redeem(participant.inviteToken)
        advanceTo(session, StudyStep.WELCOME, StudyStep.BLOCK_1_ROUTE)

        mockMvc.perform(
            post("/api/research/questionnaire").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(questionnaireBody(satisfaction = 2))
        ).andExpect(status().isOk)

        mockMvc.perform(
            post("/api/research/questionnaire").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(questionnaireBody(satisfaction = 5))
        ).andExpect(status().isOk)

        val saved = questionnaireAnswerRepository.findAll().filter { it.participantId == participant.id }
        check(saved.size == 7) { "resubmission should replace, not duplicate - got ${saved.size} rows" }
        val satisfaction = saved.first { it.item == QuestionnaireItem.SATISFACTION }
        check(satisfaction.value == 5) { "expected the resubmitted value 5, got ${satisfaction.value}" }
    }

    @Test
    fun `submitting an incomplete questionnaire is rejected`() {
        val participant = seedParticipant()
        val session = redeem(participant.inviteToken)
        advanceTo(session, StudyStep.WELCOME, StudyStep.BLOCK_1_ROUTE)

        // The coverage check is a service-level require(), not bean validation,
        // so ApiExceptionHandler doesn't map it - same pre-existing gap as
        // SliderProfileService.saveSliderValues's identical check. It surfaces
        // as an uncaught IllegalArgumentException rather than a 4xx response.
        val thrown = assertFailsWith<ServletException> {
            mockMvc.perform(
                post("/api/research/questionnaire").session(session)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"answers":[{"item":"MATCHES_INTERESTS","value":5}]}""")
            )
        }
        check(thrown.cause is IllegalArgumentException) { "expected IllegalArgumentException, got ${thrown.cause}" }
    }

    @Test
    fun `creating an invite needs the admin secret`() {
        mockMvc.perform(
            post("/admin/invites").header("X-Admin-Secret", "wrong")
                .contentType(MediaType.APPLICATION_JSON).content("{}")
        ).andExpect(status().isForbidden)

        mockMvc.perform(
            post("/admin/invites").header("X-Admin-Secret", "local-dev-secret")
                .contentType(MediaType.APPLICATION_JSON).content("""{"label":"pilot"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].token").isNotEmpty)
            .andExpect(jsonPath("$[0].inviteLink").isNotEmpty)
    }

    private fun redeem(token: String): MockHttpSession {
        val session = MockHttpSession()
        mockMvc.perform(post("/invite/{token}", token).session(session)).andExpect(status().isOk)
        // The filter and resolver both read this attribute off the session.
        check(session.getAttribute(SessionAttributes.PARTICIPANT_ID) != null)
        return session
    }

    // Walks the session through `steps` in order via /advance, e.g.
    // advanceTo(session, WELCOME, BLOCK_1_ROUTE) leaves currentStep at BLOCK_1_ROUTE.
    private fun advanceTo(session: MockHttpSession, vararg steps: StudyStep) {
        steps.forEach { step ->
            mockMvc.perform(
                post("/api/research/progress/advance").session(session)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"completedStep":"${step.name}"}""")
            ).andExpect(status().isOk)
        }
    }

    private fun questionnaireBody(satisfaction: Int = 4): String {
        val values = QuestionnaireItem.entries.associateWith { if (it == QuestionnaireItem.SATISFACTION) satisfaction else 3 }
        val answers = values.entries.joinToString(",") { (item, value) -> """{"item":"${item.name}","value":$value}""" }
        return """{"answers":[$answers]}"""
    }

    private fun assertTokenStatus(token: String, expected: TokenStatus) {
        val reloaded = participantRepository.findByInviteToken(token)
        check(reloaded?.tokenStatus == expected) { "expected $expected but was ${reloaded?.tokenStatus}" }
    }
}
