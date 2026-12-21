package com.markus.basecamp.music.piano

import com.markus.basecamp.core.CurrentUserProvider
import jakarta.validation.Valid
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate

/** Music > Piano. The caller's identity always comes from the session. */
@RestController
@RequestMapping("/api/music/piano")
class PianoController(
    private val piano: PianoService,
    private val currentUser: CurrentUserProvider,
) {
    private val userId: Long get() = currentUser.get().id

    @GetMapping("/settings")
    fun settings() = piano.settings(userId)

    @PutMapping("/settings")
    fun updateSettings(@Valid @RequestBody request: PianoSettingsRequest) = piano.updateSettings(userId, request)

    /** The user's routines, to pick which one the daily challenge ticks off. */
    @GetMapping("/routines")
    fun routines() = piano.routineOptions(userId)

    @PostMapping("/routines")
    @ResponseStatus(HttpStatus.CREATED)
    fun createRoutine(@Valid @RequestBody request: CreateChallengeRoutineRequest) =
        piano.createChallengeRoutine(userId, request)

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    fun recordPractice(@Valid @RequestBody request: PracticeSessionRequest) = piano.recordPractice(userId, request)

    @GetMapping("/daily/{date}")
    fun challenge(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate): ChallengeResponse {
        val user = userId
        return try {
            piano.challenge(user, date)
        } catch (e: DataIntegrityViolationException) {
            // two tabs opened the day's first challenge at the same moment: the other one created it, so read that
            piano.challenge(user, date)
        }
    }

    @PostMapping("/daily/{date}/attempts")
    fun submitChallenge(
        @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate,
        @Valid @RequestBody request: ChallengeAttemptRequest,
    ) = piano.submitChallenge(userId, date, request)

    @GetMapping("/stats")
    fun stats(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate) = piano.stats(userId, date)
}
