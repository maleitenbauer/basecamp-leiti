package com.markus.basecamp.music.piano

import com.markus.basecamp.core.ReportWeek
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** 2026-03-02 is a Monday. */
class PianoReportTest {

    private val monday = LocalDate.of(2026, 3, 2)
    private val wednesday = monday.plusDays(2)

    private fun week(today: LocalDate) = ReportWeek(monday, today, ZoneOffset.UTC)

    private fun session(day: LocalDate, notes: Int, correct: Int, kind: PianoSessionKind = PianoSessionKind.PRACTICE) =
        PianoSession(1, kind, day, notes, correct, notes * 2000L)

    private fun challenge(day: LocalDate, passed: Boolean) =
        PianoDailyChallenge(1, day, "T:E4,T:F4", 80).also {
            it.attempts = 1
            if (passed) it.passedAt = Instant.now()
        }

    @Test
    fun `nothing played means no section`() {
        assertNull(PianoReport.build(emptyList(), emptyList(), week(wednesday)))
    }

    @Test
    fun `practice only has no score`() {
        val section = PianoReport.build(listOf(session(monday, 20, 15), session(wednesday, 20, 19)), emptyList(), week(wednesday))
        assertNotNull(section)
        assertNull(section!!.score)
        assertEquals("40 notes read, 85% right", section.headline)
        assertEquals("2 of 3", section.stats.single { it.label == "Days practised" }.value)
    }

    @Test
    fun `challenge days give the score, judged only on days so far`() {
        val section = PianoReport.build(
            listOf(session(monday, 20, 18, PianoSessionKind.CHALLENGE), session(monday.plusDays(1), 20, 10, PianoSessionKind.CHALLENGE)),
            listOf(challenge(monday, true), challenge(monday.plusDays(1), false)),
            week(wednesday),
        )!!
        assertEquals(1.0 / 3, section.score!!, 1e-9)
        assertEquals("Daily challenge passed on 1 of 3 days", section.headline)
        assertTrue(section.bars!!.bars.drop(3).all { it.future })
    }
}
