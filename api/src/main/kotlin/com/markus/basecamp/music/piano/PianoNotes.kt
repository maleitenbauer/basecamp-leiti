package com.markus.basecamp.music.piano

import kotlin.random.Random

enum class Clef { TREBLE, BASS }

/** Which staves notes are drawn from; BOTH mixes treble and bass notes. */
enum class ClefChoice { TREBLE, BASS, BOTH }

enum class NoteNaming { ENGLISH, GERMAN }

/**
 * A note as written on a staff: letter ([step] 0 = C … 6 = B), [octave] (scientific pitch, C4 = middle C) and
 * [accidental] (-1 flat, 0 natural, +1 sharp). The spelling matters for drawing (F#4 and Gb4 sit on different lines);
 * the pitch matters for checking an answer, so both are here.
 */
data class StaffNote(val clef: Clef, val step: Int, val octave: Int, val accidental: Int = 0) {

    init {
        require(step in 0..6) { "step must be 0..6" }
        require(accidental in -1..1) { "accidental must be -1..1" }
    }

    /** Diatonic position, counting every line and space: C4 = 28, D4 = 29 … */
    val diatonic: Int get() = octave * 7 + step

    val midi: Int get() = 12 * (octave + 1) + SEMITONES[step] + accidental

    val pitchClass: Int get() = Math.floorMod(midi, 12)

    /** "F#4", "Bb3", "C4". */
    val spelled: String get() = "${LETTERS[step]}${ACCIDENTAL_SIGNS[accidental + 1]}$octave"

    /** How it is stored in a challenge: "T:F#4". */
    val token: String get() = "${clef.name.first()}:$spelled"

    companion object {
        const val LETTERS = "CDEFGAB"
        private val SEMITONES = intArrayOf(0, 2, 4, 5, 7, 9, 11)
        private val ACCIDENTAL_SIGNS = arrayOf("b", "", "#")
        private val SPELLED = Regex("^([A-G])([#b]?)(-?\\d)$")

        fun parse(clef: Clef, spelled: String): StaffNote {
            val m = SPELLED.matchEntire(spelled.trim()) ?: throw IllegalArgumentException("Not a note: $spelled")
            val (letter, sign, octave) = m.destructured
            return StaffNote(clef, LETTERS.indexOf(letter), octave.toInt(), if (sign == "#") 1 else if (sign == "b") -1 else 0)
        }

        fun parseToken(token: String): StaffNote {
            val (clef, note) = token.split(':', limit = 2).takeIf { it.size == 2 }
                ?: throw IllegalArgumentException("Not a note token: $token")
            return parse(if (clef == "B") Clef.BASS else Clef.TREBLE, note)
        }

        fun fromDiatonic(clef: Clef, diatonic: Int, accidental: Int = 0) =
            StaffNote(clef, Math.floorMod(diatonic, 7), Math.floorDiv(diatonic, 7), accidental)
    }
}

/**
 * Which notes exist for a given setting, and how answers are judged. Mirrored in the frontend
 * (web/src/modules/music/piano/notes.ts) for practice, which runs in the browser; the daily challenge is generated
 * here so it can be checked here.
 */
object PianoNotes {

    /** Bottom and top staff line, as diatonic positions: treble E4–F5, bass G2–A3. */
    fun staffLines(clef: Clef): IntRange = when (clef) {
        Clef.TREBLE -> 30..38
        Clef.BASS -> 18..26
    }

    /**
     * Every note that needs at most [ledgerLines] ledger lines: 0 is the staff plus the notes just outside it
     * (treble D4–G5), 1 adds C4/B3 and A5/B5, and so on. With [accidentals], every note also comes sharp and flat —
     * except the spellings nobody reads in a beginner's drill (E#, Fb, B#, Cb).
     */
    fun pool(clef: Clef, ledgerLines: Int, accidentals: Boolean): List<StaffNote> {
        require(ledgerLines in 0..3)
        val lines = staffLines(clef)
        val range = (lines.first - 1 - 2 * ledgerLines)..(lines.last + 1 + 2 * ledgerLines)
        return range.flatMap { d ->
            val natural = StaffNote.fromDiatonic(clef, d)
            if (!accidentals) {
                listOf(natural)
            } else {
                listOfNotNull(
                    natural,
                    natural.copy(accidental = 1).takeUnless { natural.step == 2 || natural.step == 6 }, // E#, B#
                    natural.copy(accidental = -1).takeUnless { natural.step == 3 || natural.step == 0 }, // Fb, Cb
                )
            }
        }
    }

    fun pool(choice: ClefChoice, ledgerLines: Int, accidentals: Boolean): List<StaffNote> = when (choice) {
        ClefChoice.TREBLE -> pool(Clef.TREBLE, ledgerLines, accidentals)
        ClefChoice.BASS -> pool(Clef.BASS, ledgerLines, accidentals)
        ClefChoice.BOTH -> pool(Clef.TREBLE, ledgerLines, accidentals) + pool(Clef.BASS, ledgerLines, accidentals)
    }

    /** Naturals are what you read most, so a sharp or flat comes up about a third of the time when they're on. */
    private fun weight(note: StaffNote) = if (note.accidental == 0) 4 else 1

    /**
     * A fixed sequence for one user and day: the same inputs always give the same notes, and the same note never
     * comes twice in a row.
     */
    fun challenge(seed: Long, pool: List<StaffNote>, length: Int): List<StaffNote> {
        require(pool.size >= 2 && length > 0)
        val random = Random(seed)
        val total = pool.sumOf { weight(it) }
        val notes = ArrayList<StaffNote>(length)
        while (notes.size < length) {
            var r = random.nextInt(total)
            val pick = pool.first { r -= weight(it); r < 0 }
            if (pick != notes.lastOrNull()) notes += pick
        }
        return notes
    }

    /**
     * Note-name buttons and the on-screen keyboard answer a pitch class (any C is a C); a MIDI keyboard with
     * "exact octave" on has to hit the very key. Enharmonics count: F# and Gb are the same key.
     */
    fun isCorrect(shown: StaffNote, answerMidi: Int, exactOctave: Boolean): Boolean =
        if (exactOctave) answerMidi == shown.midi else Math.floorMod(answerMidi, 12) == shown.pitchClass

    fun passed(correct: Int, total: Int, passPercent: Int): Boolean = total > 0 && correct * 100 >= passPercent * total
}
