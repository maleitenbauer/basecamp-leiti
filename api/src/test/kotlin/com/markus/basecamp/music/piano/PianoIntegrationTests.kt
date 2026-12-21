package com.markus.basecamp.music.piano

import com.markus.basecamp.logbook.RoutineApi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.web.server.ResponseStatusException
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Runs against a real Postgres, so the V15 migration and Hibernate schema validation are exercised too. Skipped
 * automatically where Docker is unavailable. New users have no saved zone, so "today" is today in UTC.
 */
@SpringBootTest(
    properties = [
        "basecamp.bootstrap-admin.username=admin",
        "basecamp.bootstrap-admin.password=correct-horse-battery",
        "basecamp.scheduling.enabled=false",
    ],
)
@Testcontainers(disabledWithoutDocker = true)
class PianoIntegrationTests {

    companion object {
        @Container
        @ServiceConnection
        @JvmStatic
        val postgres = PostgreSQLContainer<Nothing>("postgres:17")
    }

    @Autowired
    lateinit var piano: PianoService

    @Autowired
    lateinit var routines: RoutineApi

    @Autowired
    lateinit var jdbc: JdbcTemplate

    private val today: LocalDate get() = LocalDate.now(ZoneOffset.UTC)

    private fun newUser(name: String): Long = jdbc.queryForObject(
        "insert into core.app_user (username, password_hash, role) values (?, 'x', 'USER') returning id",
        Long::class.java,
        name,
    )!!

    private fun routineDone(routineId: Long, day: LocalDate): Boolean = jdbc.queryForObject(
        "select count(*) from logbook.routine_completion where routine_id = ? and day = ?",
        Long::class.java,
        routineId,
        day,
    )!! > 0

    /** Answers every note right except the first [wrong]. */
    private fun answers(challenge: ChallengeResponse, wrong: Int) = ChallengeAttemptRequest(
        challenge.notes.mapIndexed { i, n ->
            val midi = StaffNote.parse(n.clef, n.note).midi
            AttemptRequest(answer = if (i < wrong) midi + 1 else midi, exactOctave = true, ms = 1500)
        },
    )

    @Test
    fun `the daily challenge is fixed for the day and follows the settings`() {
        val user = newUser("piano-fixed")
        piano.updateSettings(user, PianoSettingsRequest(clef = ClefChoice.BASS, ledgerLines = 0, challengeLength = 12))

        val first = piano.challenge(user, today)
        assertEquals(12, first.notes.size)
        assertTrue(first.notes.all { it.clef == Clef.BASS })
        assertEquals(first.notes, piano.challenge(user, today).notes)
        assertEquals(10, first.toPass) // 80% of 12, rounded up
        assertFalse(first.passed)
        assertFalse(first.active)

        // changing the settings doesn't change a challenge that already exists
        piano.updateSettings(user, PianoSettingsRequest(clef = ClefChoice.TREBLE, challengeLength = 30))
        assertEquals(first.notes, piano.challenge(user, today).notes)
    }

    @Test
    fun `passing ticks off the linked routine once, failing doesn't`() {
        val user = newUser("piano-routine")
        val settings = piano.createChallengeRoutine(user, CreateChallengeRoutineRequest("Piano sight reading", today))
        val routineId = settings.challengeRoutine!!.id
        assertEquals("Piano sight reading", settings.challengeRoutine!!.name)
        assertTrue(routines.list(user).any { it.id == routineId })

        val challenge = piano.challenge(user, today)
        val failed = piano.submitChallenge(user, today, answers(challenge, wrong = 10))
        assertFalse(failed.passed)
        assertFalse(failed.routineTicked)
        assertFalse(routineDone(routineId, today))

        val passed = piano.submitChallenge(user, today, answers(challenge, wrong = 2)) // 18 of 20
        assertTrue(passed.passed)
        assertTrue(passed.newlyPassed)
        assertTrue(passed.routineTicked)
        assertEquals("Piano sight reading", passed.routineName)
        assertEquals(1, passed.streak)
        assertTrue(routineDone(routineId, today))
        assertEquals(18, passed.challenge.bestCorrect)
        assertEquals(2, passed.challenge.attempts)

        val again = piano.submitChallenge(user, today, answers(challenge, wrong = 0))
        assertTrue(again.passed)
        assertFalse(again.newlyPassed)
        assertFalse(again.routineTicked)
        assertEquals(20, again.challenge.bestCorrect)
    }

    @Test
    fun `a deleted routine is reported as missing and skipped`() {
        val user = newUser("piano-missing")
        val routineId = piano.createChallengeRoutine(user, CreateChallengeRoutineRequest("Piano", today)).challengeRoutine!!.id
        jdbc.update("delete from logbook.routine where id = ?", routineId)

        assertTrue(piano.settings(user).challengeRoutine!!.missing)
        val challenge = piano.challenge(user, today)
        val result = piano.submitChallenge(user, today, answers(challenge, wrong = 0))
        assertTrue(result.passed)
        assertFalse(result.routineTicked)
    }

    @Test
    fun `routines of other users can't be linked`() {
        val owner = newUser("piano-owner")
        val other = newUser("piano-other")
        val routineId = routines.createDaily(owner, "Mine", today).id
        val e = assertThrows<ResponseStatusException> {
            piano.updateSettings(other, PianoSettingsRequest(challengeRoutineId = routineId))
        }
        assertEquals(400, e.statusCode.value())
    }

    @Test
    fun `practice is scored on the server and feeds the note stats`() {
        val user = newUser("piano-practice")
        val result = piano.recordPractice(
            user,
            PracticeSessionRequest(
                today,
                listOf(
                    PracticeAttemptRequest(Clef.TREBLE, "E4", answer = 76, ms = 1000), // any E counts
                    PracticeAttemptRequest(Clef.TREBLE, "E4", answer = 64, exactOctave = true, ms = 3000),
                    PracticeAttemptRequest(Clef.TREBLE, "F#4", answer = 65, ms = 999_999), // wrong, and capped
                ),
            ),
        )
        assertEquals(listOf(true, true, false), result.results)

        val stats = piano.stats(user, today)
        assertEquals(1, stats.totalSessions)
        val e4 = stats.notes.single { it.note == "E4" }
        assertEquals(2, e4.attempts)
        assertEquals(2, e4.correct)
        assertEquals(2000, e4.averageMs)
        assertEquals(30_000, stats.notes.single { it.note == "F#4" }.averageMs)
        assertEquals(3, stats.days.last().notes)
        assertTrue(piano.challenge(user, today).active)
    }

    @Test
    fun `wrong number of answers and implausible dates are rejected`() {
        val user = newUser("piano-bad")
        val challenge = piano.challenge(user, today)
        val short = ChallengeAttemptRequest(listOf(AttemptRequest(60, false, 100)))
        assertEquals(409, assertThrows<ResponseStatusException> { piano.submitChallenge(user, today, short) }.statusCode.value())
        assertEquals(400, assertThrows<ResponseStatusException> { piano.challenge(user, today.plusDays(10)) }.statusCode.value())
        assertEquals(404, assertThrows<ResponseStatusException> {
            piano.submitChallenge(user, today.minusDays(1), answers(challenge, 0))
        }.statusCode.value())
        assertNull(piano.settings(user).challengeRoutine)
    }
}
