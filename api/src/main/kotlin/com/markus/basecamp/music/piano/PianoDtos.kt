package com.markus.basecamp.music.piano

import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.time.LocalDate

/** The linked routine; [missing] when it has been deleted since (passing then ticks nothing off). */
data class LinkedRoutineResponse(val id: Long, val name: String?, val missing: Boolean)

data class PianoSettingsResponse(
    val clef: ClefChoice,
    val ledgerLines: Int,
    val accidentals: Boolean,
    val noteNaming: NoteNaming,
    val challengeLength: Int,
    val challengePassPercent: Int,
    val challengeRoutine: LinkedRoutineResponse?,
)

data class PianoSettingsRequest(
    val clef: ClefChoice = ClefChoice.TREBLE,
    @field:Min(0) @field:Max(3) val ledgerLines: Int = 1,
    val accidentals: Boolean = false,
    val noteNaming: NoteNaming = NoteNaming.ENGLISH,
    @field:Min(5) @field:Max(100) val challengeLength: Int = 20,
    @field:Min(50) @field:Max(100) val challengePassPercent: Int = 80,
    /** null = passing the challenge ticks off no routine. */
    val challengeRoutineId: Long? = null,
)

data class CreateChallengeRoutineRequest(
    @field:NotBlank @field:Size(max = 200) val name: String,
    /** The user's today; the new routine starts on it. */
    val date: LocalDate,
)

data class RoutineOptionResponse(val id: Long, val name: String)

/** A note to read: which staff, and how it is written ("F#4"). */
data class NoteDto(val clef: Clef, val note: String)

/**
 * One answered note. [answer] is a MIDI note number: note-name buttons and the on-screen keyboard send any octave
 * with [exactOctave] false (only the pitch class is judged); a MIDI keyboard can send [exactOctave] true.
 */
data class AttemptRequest(
    @field:Min(0) @field:Max(127) val answer: Int,
    val exactOctave: Boolean = false,
    /** How long it took to answer, in milliseconds. Capped when stored so a coffee break doesn't skew the stats. */
    @field:Min(0) val ms: Long,
)

/** A practice note with its answer; practice notes are picked in the browser, so they come with the attempt. */
data class PracticeAttemptRequest(
    val clef: Clef,
    @field:NotBlank @field:Size(max = 4) val note: String,
    @field:Min(0) @field:Max(127) val answer: Int,
    val exactOctave: Boolean = false,
    @field:Min(0) val ms: Long,
)

data class PracticeSessionRequest(
    /** The user's today. */
    val date: LocalDate,
    @field:NotEmpty @field:Size(max = 500) @field:Valid val attempts: List<PracticeAttemptRequest>,
)

data class ChallengeAttemptRequest(
    /** One answer per challenge note, in order. */
    @field:NotEmpty @field:Size(max = 100) @field:Valid val attempts: List<AttemptRequest>,
)

data class SessionResultResponse(
    val notes: Int,
    val correct: Int,
    val averageMs: Long,
    /** Per note, in order: whether it was right. */
    val results: List<Boolean>,
)

data class ChallengeResponse(
    val date: LocalDate,
    val notes: List<NoteDto>,
    val passPercent: Int,
    /** How many correct answers it takes to pass. */
    val toPass: Int,
    val attempts: Int,
    val bestCorrect: Int?,
    val passed: Boolean,
    /** Days in a row with a passed challenge, up to today (today not passed yet doesn't break it). */
    val streak: Int,
    val routine: LinkedRoutineResponse?,
    /** The user has practised or tried a challenge before; the dashboard only counts the challenge then. */
    val active: Boolean,
)

data class ChallengeResultResponse(
    val result: SessionResultResponse,
    val passed: Boolean,
    /** This attempt was the one that passed it. */
    val newlyPassed: Boolean,
    /** The linked routine was checked off by this attempt. */
    val routineTicked: Boolean,
    val routineName: String?,
    val streak: Int,
    val challenge: ChallengeResponse,
)

data class NoteStatResponse(
    val clef: Clef,
    val note: String,
    val attempts: Int,
    val correct: Int,
    val averageMs: Long,
)

data class DayResponse(val date: LocalDate, val notes: Int, val correct: Int, val challengePassed: Boolean)

data class PianoStatsResponse(
    val totalSessions: Long,
    val notes: List<NoteStatResponse>,
    /** The last 30 days up to the given date, oldest first. */
    val days: List<DayResponse>,
    val streak: Int,
    val bestStreak: Int,
)
