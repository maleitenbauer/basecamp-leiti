package com.markus.basecamp.music.piano

import java.time.LocalDate

/** Pure, so it can be tested without a database. */
object PianoStreaks {

    /** Passed days in a row ending today — or yesterday, since today isn't over and hasn't broken anything yet. */
    fun current(passed: Set<LocalDate>, today: LocalDate): Int {
        var day = if (today in passed) today else today.minusDays(1)
        var count = 0
        while (day in passed) {
            count++
            day = day.minusDays(1)
        }
        return count
    }

    fun best(passed: Set<LocalDate>): Int {
        var best = 0
        for (day in passed) {
            if (day.minusDays(1) in passed) continue // not the start of a run
            var length = 0
            var d = day
            while (d in passed) {
                length++
                d = d.plusDays(1)
            }
            best = maxOf(best, length)
        }
        return best
    }
}
