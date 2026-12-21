package com.markus.basecamp.music.piano

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.io.Serializable
import java.time.Instant
import java.time.LocalDate

enum class PianoSessionKind { PRACTICE, CHALLENGE }

/** One row per user, created lazily on first save. */
@Entity
@Table(name = "piano_settings", schema = "music")
class PianoSettings(
    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    val userId: Long,
) {
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    var clef: ClefChoice = ClefChoice.TREBLE

    @Column(nullable = false)
    var ledgerLines: Int = 1

    @Column(nullable = false)
    var accidentals: Boolean = false

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    var noteNaming: NoteNaming = NoteNaming.ENGLISH

    @Column(nullable = false)
    var challengeLength: Int = 20

    @Column(nullable = false)
    var challengePassPercent: Int = 80

    /** Soft reference to a logbook routine, ticked off when the daily challenge is passed. */
    var challengeRoutineId: Long? = null
}

@Entity
@Table(name = "piano_session", schema = "music")
class PianoSession(
    @Column(nullable = false, updatable = false)
    val userId: Long,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    val kind: PianoSessionKind,

    @Column(nullable = false, updatable = false)
    val day: LocalDate,

    @Column(nullable = false, updatable = false)
    val notes: Int,

    @Column(nullable = false, updatable = false)
    val correct: Int,

    @Column(nullable = false, updatable = false)
    val totalMs: Long,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
}

@Embeddable
data class PianoNoteStatId(
    @Column(name = "user_id", nullable = false)
    val userId: Long = 0,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    val clef: Clef = Clef.TREBLE,

    @Column(nullable = false, length = 4)
    val note: String = "",
) : Serializable

@Entity
@Table(name = "piano_note_stat", schema = "music")
class PianoNoteStat(
    @EmbeddedId
    val id: PianoNoteStatId,
) {
    @Column(nullable = false)
    var attempts: Int = 0

    @Column(nullable = false)
    var correct: Int = 0

    @Column(nullable = false)
    var totalMs: Long = 0

    @Column(nullable = false)
    var lastSeen: Instant = Instant.now()
}

@Entity
@Table(name = "piano_daily_challenge", schema = "music")
class PianoDailyChallenge(
    @Column(nullable = false, updatable = false)
    val userId: Long,

    @Column(nullable = false, updatable = false)
    val day: LocalDate,

    /** Comma-separated [StaffNote.token]s. */
    @Column(nullable = false, updatable = false, length = 1000)
    val notes: String,

    @Column(nullable = false, updatable = false)
    val passPercent: Int,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(nullable = false)
    var attempts: Int = 0

    var bestCorrect: Int? = null

    var passedAt: Instant? = null

    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()

    fun noteList(): List<StaffNote> = notes.split(',').map { StaffNote.parseToken(it) }
}

interface PianoSettingsRepository : JpaRepository<PianoSettings, Long>

interface PianoSessionRepository : JpaRepository<PianoSession, Long> {
    fun findAllByUserIdAndDayBetween(userId: Long, from: LocalDate, to: LocalDate): List<PianoSession>
    fun existsByUserId(userId: Long): Boolean
    fun countByUserId(userId: Long): Long
}

interface PianoNoteStatRepository : JpaRepository<PianoNoteStat, PianoNoteStatId> {
    fun findAllByIdUserId(userId: Long): List<PianoNoteStat>
}

interface PianoDailyChallengeRepository : JpaRepository<PianoDailyChallenge, Long> {
    fun findByUserIdAndDay(userId: Long, day: LocalDate): PianoDailyChallenge?
    fun findAllByUserIdAndPassedAtIsNotNullAndDayBetween(userId: Long, from: LocalDate, to: LocalDate): List<PianoDailyChallenge>
    fun findAllByUserIdAndDayBetween(userId: Long, from: LocalDate, to: LocalDate): List<PianoDailyChallenge>
}
