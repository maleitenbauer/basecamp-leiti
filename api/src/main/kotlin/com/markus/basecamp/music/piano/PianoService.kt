package com.markus.basecamp.music.piano

import com.markus.basecamp.core.Notifier
import com.markus.basecamp.logbook.RoutineApi
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/** Every method takes the calling user's id and only touches that user's data. */
@Service
@Transactional
class PianoService(
    private val settingsRepo: PianoSettingsRepository,
    private val sessions: PianoSessionRepository,
    private val stats: PianoNoteStatRepository,
    private val challenges: PianoDailyChallengeRepository,
    private val routineApi: RoutineApi,
    private val notifier: Notifier,
) {

    // ---- settings ----

    @Transactional(readOnly = true)
    fun settings(userId: Long): PianoSettingsResponse = settingsOf(userId).toResponse(userId)

    fun updateSettings(userId: Long, request: PianoSettingsRequest): PianoSettingsResponse {
        val routineId = request.challengeRoutineId
        if (routineId != null && routineApi.find(userId, routineId) == null) throw bad("That routine doesn't exist")
        val s = settingsRepo.findById(userId).orElseGet { PianoSettings(userId) }
        s.clef = request.clef
        s.ledgerLines = request.ledgerLines
        s.accidentals = request.accidentals
        s.noteNaming = request.noteNaming
        s.challengeLength = request.challengeLength
        s.challengePassPercent = request.challengePassPercent
        s.challengeRoutineId = routineId
        return settingsRepo.save(s).toResponse(userId)
    }

    @Transactional(readOnly = true)
    fun routineOptions(userId: Long) = routineApi.list(userId).map { RoutineOptionResponse(it.id, it.name) }

    /** Creates an "every day" routine and links it, for "make me a routine for this". */
    fun createChallengeRoutine(userId: Long, request: CreateChallengeRoutineRequest): PianoSettingsResponse {
        checkDate(userId, request.date)
        val routine = routineApi.createDaily(userId, request.name.trim(), request.date)
        val s = settingsRepo.findById(userId).orElseGet { PianoSettings(userId) }
        s.challengeRoutineId = routine.id
        return settingsRepo.save(s).toResponse(userId)
    }

    // ---- practice ----

    fun recordPractice(userId: Long, request: PracticeSessionRequest): SessionResultResponse {
        checkDate(userId, request.date)
        val scored = request.attempts.map { a ->
            val note = try {
                StaffNote.parse(a.clef, a.note)
            } catch (e: IllegalArgumentException) {
                throw bad("Not a note: ${a.note}")
            }
            if (note.midi !in 0..127) throw bad("Not a note: ${a.note}")
            Scored(note, PianoNotes.isCorrect(note, a.answer, a.exactOctave), capMs(a.ms))
        }
        return record(userId, PianoSessionKind.PRACTICE, request.date, scored)
    }

    // ---- daily challenge ----

    /**
     * The challenge for [day], created from the current settings the first time it's asked for. Only days around
     * today (in the user's zone) can be created; looking at an older one that exists is fine.
     */
    fun challenge(userId: Long, day: LocalDate): ChallengeResponse {
        val challenge = challenges.findByUserIdAndDay(userId, day) ?: run {
            checkDate(userId, day)
            createChallenge(userId, day)
        }
        return challenge.toResponse(userId)
    }

    fun submitChallenge(userId: Long, day: LocalDate, request: ChallengeAttemptRequest): ChallengeResultResponse {
        val challenge = challenges.findByUserIdAndDay(userId, day)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "There is no challenge for that day")
        val notes = challenge.noteList()
        if (request.attempts.size != notes.size) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "The challenge has ${notes.size} notes; reload it and try again")
        }

        val scored = notes.zip(request.attempts) { note, a ->
            Scored(note, PianoNotes.isCorrect(note, a.answer, a.exactOctave), capMs(a.ms))
        }
        val result = record(userId, PianoSessionKind.CHALLENGE, day, scored)

        challenge.attempts += 1
        challenge.bestCorrect = maxOf(challenge.bestCorrect ?: 0, result.correct)
        val passedNow = PianoNotes.passed(result.correct, notes.size, challenge.passPercent)
        val newlyPassed = passedNow && challenge.passedAt == null
        if (newlyPassed) challenge.passedAt = Instant.now()

        // tick the routine off on the challenge's day, once, when it's first passed
        var routineName: String? = null
        val routineTicked = newlyPassed && settingsOf(userId).challengeRoutineId?.let { routineId ->
            routineName = routineApi.find(userId, routineId)?.name
            routineApi.checkOff(userId, routineId, day)
        } == true

        val response = challenge.toResponse(userId)
        return ChallengeResultResponse(
            result = result,
            passed = challenge.passedAt != null,
            newlyPassed = newlyPassed,
            routineTicked = routineTicked,
            routineName = if (routineTicked) routineName else null,
            streak = response.streak,
            challenge = response,
        )
    }

    // ---- stats ----

    @Transactional(readOnly = true)
    fun stats(userId: Long, today: LocalDate): PianoStatsResponse {
        val from = today.minusDays(29)
        val byDay = sessions.findAllByUserIdAndDayBetween(userId, from, today).groupBy { it.day }
        val passed = passedDays(userId, today)
        return PianoStatsResponse(
            totalSessions = sessions.countByUserId(userId),
            notes = stats.findAllByIdUserId(userId)
                .sortedWith(compareBy({ it.id.clef }, { StaffNote.parse(it.id.clef, it.id.note).diatonic }, { it.id.note }))
                .map {
                    NoteStatResponse(it.id.clef, it.id.note, it.attempts, it.correct, if (it.attempts == 0) 0 else it.totalMs / it.attempts)
                },
            days = (0L..29L).map { from.plusDays(it) }.map { day ->
                val mine = byDay[day].orEmpty()
                DayResponse(day, mine.sumOf { it.notes }, mine.sumOf { it.correct }, day in passed)
            },
            streak = PianoStreaks.current(passed, today),
            bestStreak = PianoStreaks.best(passed),
        )
    }

    // ---- internals ----

    private data class Scored(val note: StaffNote, val correct: Boolean, val ms: Long)

    private fun record(userId: Long, kind: PianoSessionKind, day: LocalDate, scored: List<Scored>): SessionResultResponse {
        val correct = scored.count { it.correct }
        val totalMs = scored.sumOf { it.ms }
        sessions.save(PianoSession(userId, kind, day, scored.size, correct, totalMs))

        val now = Instant.now()
        val existing = stats.findAllById(scored.map { PianoNoteStatId(userId, it.note.clef, it.note.spelled) }.distinct())
            .associateBy { it.id }
            .toMutableMap()
        scored.forEach { s ->
            val id = PianoNoteStatId(userId, s.note.clef, s.note.spelled)
            val stat = existing.getOrPut(id) { PianoNoteStat(id) }
            stat.attempts += 1
            if (s.correct) stat.correct += 1
            stat.totalMs += s.ms
            stat.lastSeen = now
        }
        stats.saveAll(existing.values)

        return SessionResultResponse(scored.size, correct, if (scored.isEmpty()) 0 else totalMs / scored.size, scored.map { it.correct })
    }

    private fun createChallenge(userId: Long, day: LocalDate): PianoDailyChallenge {
        val s = settingsOf(userId)
        val pool = PianoNotes.pool(s.clef, s.ledgerLines, s.accidentals)
        val seed = userId * 1_000_003L + day.toEpochDay()
        val notes = PianoNotes.challenge(seed, pool, s.challengeLength)
        return challenges.save(PianoDailyChallenge(userId, day, notes.joinToString(",") { it.token }, s.challengePassPercent))
    }

    private fun PianoDailyChallenge.toResponse(userId: Long): ChallengeResponse {
        val notes = noteList()
        val passedDays = passedDays(userId, day)
        return ChallengeResponse(
            date = day,
            notes = notes.map { NoteDto(it.clef, it.spelled) },
            passPercent = passPercent,
            toPass = ceil(notes.size * passPercent / 100.0).toInt(),
            attempts = attempts,
            bestCorrect = bestCorrect,
            passed = passedAt != null,
            streak = PianoStreaks.current(passedDays, day),
            routine = linkedRoutine(userId, settingsOf(userId).challengeRoutineId),
            active = attempts > 0 || sessions.existsByUserId(userId),
        )
    }

    private fun passedDays(userId: Long, upTo: LocalDate): Set<LocalDate> =
        challenges.findAllByUserIdAndPassedAtIsNotNullAndDayBetween(userId, upTo.minusDays(STREAK_LOOKBACK_DAYS), upTo)
            .map { it.day }
            .toSet()

    private fun settingsOf(userId: Long): PianoSettings = settingsRepo.findById(userId).orElseGet { PianoSettings(userId) }

    private fun PianoSettings.toResponse(userId: Long) = PianoSettingsResponse(
        clef = clef,
        ledgerLines = ledgerLines,
        accidentals = accidentals,
        noteNaming = noteNaming,
        challengeLength = challengeLength,
        challengePassPercent = challengePassPercent,
        challengeRoutine = linkedRoutine(userId, challengeRoutineId),
    )

    private fun linkedRoutine(userId: Long, routineId: Long?): LinkedRoutineResponse? {
        routineId ?: return null
        val routine = routineApi.find(userId, routineId)
        return LinkedRoutineResponse(routineId, routine?.name, routine == null)
    }

    /** The browser sends its local date; accept it only when it's plausible for the user's time zone. */
    private fun checkDate(userId: Long, day: LocalDate) {
        val serverToday = LocalDate.now(notifier.zoneOf(userId))
        if (ChronoUnit.DAYS.between(serverToday, day).let { it < -2 || it > 2 }) throw bad("That date looks wrong")
    }

    private fun capMs(ms: Long) = ms.coerceIn(0, MAX_MS_PER_NOTE)

    private fun bad(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)

    private companion object {
        /** A note that took longer than this was a break, not a slow read. */
        const val MAX_MS_PER_NOTE = 30_000L
        const val STREAK_LOOKBACK_DAYS = 400L
    }
}
