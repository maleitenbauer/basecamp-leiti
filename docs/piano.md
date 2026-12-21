# Music > Piano

Sight-reading drills: a note appears on the staff and you name it — by tapping a key, typing its letter, or playing it
on a MIDI keyboard. Plus a **daily challenge** that, once passed, ticks off a routine in Lifestyle > Routine.
Backend package `com.markus.basecamp.music.piano`, schema `music`, endpoints under `/api/music/piano`.

## Pages

- **Practice** — pick 10, 20, 50 or ∞ notes and go. Notes you miss or read slowly come up more often (see *Adaptive
  practice*). Afterwards: score, time per note, and which notes you missed. *Notes & input* holds the settings below.
- **Daily challenge** — the same N notes all day (default 20), pass with a set share right (default 80%). Retry as
  often as you like; the best score is kept. Passing ticks off the linked routine and extends the streak.
- **Progress** — challenge streak and best streak, a 30-day strip (green = challenge passed, grey = practised), the
  notes that need work, and every note you've seen per clef with its hit rate.

## Settings

| Setting | Options | Notes |
| --- | --- | --- |
| Clef | treble, bass, both | "Both" mixes notes from both staves; each note is shown on its own staff. |
| Ledger lines | 0–3 | Every note that needs **at most** that many: 0 is the staff plus the notes right outside it (treble D4–G5), 1 adds C4/B3 and A5/B5, and so on. |
| Sharps & flats | on/off | Adds ♯ and ♭ to every note except E♯, F♭, B♯, C♭. A given sharp/flat is ¼ as likely as a natural, so about a quarter of notes have one. |
| Note names | C D E F G A B / C D E F G A H | German naming: H = B, B = B♭, Fis, Es, … (labels, feedback, and the computer keyboard: H types B, B types B♭). |
| Challenge length, pass mark | 5–100 notes, 50–100% | |
| Linked routine | any of your routines | Or "Create a daily 'Piano sight reading' routine" to make and link one in one click. |
| Exact octave on MIDI | on/off, **per device** (localStorage) | Only shown once a MIDI keyboard is connected. |

The note settings are shared by practice and the challenge. A challenge is fixed when it's first opened that day, so
changing settings affects the **next** day's challenge, not today's.

## Answering

- **On-screen keyboard** — one octave, white keys labelled. Answers the *note name*: any C is a C.
- **Computer keyboard** — the letter is the natural, Shift+letter the sharp (F♯ = Shift+F; for flats press the
  enharmonic sharp — answers are judged by pitch, so G♭ = Shift+F is right).
- **MIDI keyboard** — "Use a MIDI keyboard" asks for Web MIDI access (Chrome/Edge on desktop and Android; not Safari
  or iOS; needs HTTPS, which Tailscale Serve gives you). By default any octave counts; turn on "exact key" to have to
  hit the written octave.

Enharmonics always count: F♯4 and G♭4 are the same key. A wrong answer shows the right key in green and yours in red
for a moment, then moves on.

## The daily challenge and the routine

1. `GET /api/music/piano/daily/{date}` creates the day's challenge from the current settings the first time and
   stores the note list, so every attempt that day reads the same notes. The sequence is seeded by user and date.
2. `POST /api/music/piano/daily/{date}/attempts` sends one answer per note (MIDI number, exact-octave flag, ms). The
   **server** scores it against the stored notes — the browser never decides whether it passed.
3. The first passing attempt sets `passed_at` and calls `RoutineApi.checkOff(user, routineId, date)` — the same as
   checking the routine off on the Routine page (a timed routine logs its target minutes). Later attempts only raise
   the best score; they don't tick anything again, and failing never unticks.

The routine link is a soft reference (`challenge_routine_id`, no foreign key, because it's another module's table).
If the routine is deleted, the settings and the challenge page say so and passing simply ticks nothing.

### Module boundary

`music` depends on `logbook` only through `com.markus.basecamp.logbook.RoutineApi` — the first thing in the logbook
module's base package, which is what Spring Modulith treats as its public API. `logbook.routine` stays internal;
`RoutineApiAdapter` implements the interface on top of `RoutineService`. `ModularityTests` keeps it that way. Another
module that wants "doing X counts as routine Y" uses the same interface.

## Adaptive practice

Practice notes are picked in the browser (instant, no round trip per note) from the same pool the server uses
(`notes.ts` mirrors `PianoNotes.kt`). Each note's weight is

```
base × (1 + 3 × errorRate + slowness)
  base       = 4 for a natural, 1 for a sharp/flat
  errorRate  = (wrong + 1) / (attempts + 2)          — an unseen note counts as half-known, so new notes come early
  slowness   = min(1, averageMs / 4000)
```

and the same note never comes twice in a row. The weights start from your stored per-note stats and update after every
answer, so a note you just missed comes back within the session. When the session ends, the answers are sent to
`POST /api/music/piano/sessions`; the server re-scores them (it doesn't trust a `correct` flag) and adds them to
`music.piano_note_stat`. Time per note is capped at 30 s so a pause doesn't wreck the averages.

## Dashboard and weekly report

- Tile `music.piano`: today's challenge (start / try again / passed) and the streak. It counts towards the **Today**
  bar as one item once you've used piano practice — **unless** the challenge is linked to a routine, because that
  routine already counts it in the routines part.
- Weekly report section *Piano* (order 50): notes read and % right, time per note, days practised, and challenge days
  passed. Its score is challenge days passed ÷ days so far; a week with practice but no challenge has no score.

## How it's stored

`V15__music_piano.sql`: `music.piano_settings` (one row per user), `music.piano_session` (every finished run, kind
`PRACTICE` or `CHALLENGE`, with the user's local day), `music.piano_note_stat` (running totals per clef and written
note, e.g. `TREBLE`/`F#4`), `music.piano_daily_challenge` (one per user and day: note list as `T:F#4,B:G2,…`, pass
mark, attempts, best score, `passed_at`). The rules (`PianoNotes`, `PianoStreaks`, `PianoReport`) are pure and covered
by unit tests; `PianoIntegrationTests` covers the routine link end to end.

## Known limits / ideas

- The clef symbols are the Unicode glyphs 𝄞 and 𝄢, drawn by whichever system font has them (Noto Music, Segoe UI
  Symbol, Apple Symbols). They render on current Android, Windows and macOS; on a system without such a font they'd be
  missing, while the notes and lines are still correct.
- Single notes only. Natural next steps: intervals and chords, short melodies read left to right, key signatures,
  a grand-staff mode, and a timed "how many in 60 s" mode.
