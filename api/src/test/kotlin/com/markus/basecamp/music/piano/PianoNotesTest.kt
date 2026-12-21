package com.markus.basecamp.music.piano

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate

class PianoNotesTest {

    private fun treble(n: String) = StaffNote.parse(Clef.TREBLE, n)

    @Test
    fun `spelling and pitch`() {
        assertEquals(60, treble("C4").midi)
        assertEquals(64, treble("E4").midi)
        assertEquals(66, treble("F#4").midi)
        assertEquals(66, treble("Gb4").midi)
        assertEquals(47, StaffNote.parse(Clef.BASS, "Cb3").midi) // = B2
        assertEquals(30, treble("E4").diatonic)
        assertEquals("Bb3", StaffNote.fromDiatonic(Clef.BASS, 27, -1).spelled)
        assertEquals("T:F#4", treble("F#4").token)
        assertEquals(StaffNote.parse(Clef.BASS, "G2"), StaffNote.parseToken("B:G2"))
        assertThrows<IllegalArgumentException> { treble("H4") }
        assertThrows<IllegalArgumentException> { treble("C#") }
    }

    @Test
    fun `ledger lines mean every note that needs at most that many`() {
        assertEquals(
            listOf("D4", "E4", "F4", "G4", "A4", "B4", "C5", "D5", "E5", "F5", "G5"),
            PianoNotes.pool(Clef.TREBLE, 0, false).map { it.spelled },
        )
        PianoNotes.pool(Clef.TREBLE, 1, false).let {
            assertEquals("B3", it.first().spelled)
            assertEquals("B5", it.last().spelled)
        }
        PianoNotes.pool(Clef.BASS, 2, false).let {
            assertEquals("B1", it.first().spelled)
            assertEquals("F4", it.last().spelled)
        }
    }

    @Test
    fun `accidentals leave out E# Fb B# Cb`() {
        val pool = PianoNotes.pool(Clef.TREBLE, 0, true).map { it.spelled }
        assertTrue(listOf("F#4", "Gb4", "Bb4", "C#5", "Eb5").all { it in pool })
        assertTrue(listOf("E#4", "Fb4", "B#4", "Cb5").none { it in pool })
        assertEquals(22, PianoNotes.pool(ClefChoice.BOTH, 0, false).size)
    }

    @Test
    fun `the challenge is fixed per seed and never repeats a note back to back`() {
        val pool = PianoNotes.pool(ClefChoice.BOTH, 1, true)
        val a = PianoNotes.challenge(42, pool, 30)
        assertEquals(a, PianoNotes.challenge(42, pool, 30))
        assertNotEquals(a, PianoNotes.challenge(43, pool, 30))
        assertEquals(30, a.size)
        assertTrue(a.zipWithNext().none { (x, y) -> x == y })
        assertTrue(a.all { it in pool })
    }

    @Test
    fun `sharps and flats come up about a quarter of the time`() {
        val notes = PianoNotes.challenge(7, PianoNotes.pool(Clef.TREBLE, 1, true), 3000)
        val share = notes.count { it.accidental != 0 } / 3000.0
        assertTrue(share in 0.18..0.35, "share was $share")
    }

    @Test
    fun `answers are judged by pitch class unless the exact octave is asked for`() {
        val e4 = treble("E4")
        assertTrue(PianoNotes.isCorrect(e4, 76, exactOctave = false))
        assertFalse(PianoNotes.isCorrect(e4, 76, exactOctave = true))
        assertTrue(PianoNotes.isCorrect(e4, 64, exactOctave = true))
        assertFalse(PianoNotes.isCorrect(e4, 65, exactOctave = false))
        assertTrue(PianoNotes.isCorrect(treble("Gb4"), 66, exactOctave = true)) // the F# key
    }

    @Test
    fun passing() {
        assertTrue(PianoNotes.passed(16, 20, 80))
        assertFalse(PianoNotes.passed(15, 20, 80))
        assertTrue(PianoNotes.passed(20, 20, 100))
        assertFalse(PianoNotes.passed(0, 0, 50))
    }

    @Test
    fun streaks() {
        val today = LocalDate.of(2026, 12, 21)
        val days = setOf(1L, 2L, 3L, 6L, 7L).map { today.minusDays(it) }.toSet()
        assertEquals(3, PianoStreaks.current(days, today)) // today not done yet doesn't break it
        assertEquals(4, PianoStreaks.current(days + today, today))
        assertEquals(0, PianoStreaks.current(setOf(today.minusDays(2)), today))
        assertEquals(3, PianoStreaks.best(days))
        assertEquals(0, PianoStreaks.best(emptySet()))
    }
}
