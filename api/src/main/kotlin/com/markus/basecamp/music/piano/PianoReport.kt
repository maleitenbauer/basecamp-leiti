package com.markus.basecamp.music.piano

import com.markus.basecamp.core.ReportBars
import com.markus.basecamp.core.ReportSection
import com.markus.basecamp.core.ReportStat
import com.markus.basecamp.core.ReportSupport
import com.markus.basecamp.core.ReportWeek
import com.markus.basecamp.core.WeeklyReportContributor
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.util.Locale

/** The piano part of the weekly report: notes read, accuracy, and on how many days the daily challenge was passed. */
@Component
class PianoReportContributor(
    private val sessions: PianoSessionRepository,
    private val challenges: PianoDailyChallengeRepository,
) : WeeklyReportContributor {

    override val order = 50

    override fun section(userId: Long, week: ReportWeek): ReportSection? = PianoReport.build(
        sessions.findAllByUserIdAndDayBetween(userId, week.start, week.end),
        challenges.findAllByUserIdAndDayBetween(userId, week.start, week.end),
        week,
    )
}

/** Pure, so it can be tested without a database. */
object PianoReport {

    fun build(sessions: List<PianoSession>, challenges: List<PianoDailyChallenge>, week: ReportWeek): ReportSection? {
        val days = week.days
        if (days.isEmpty()) return null
        val thisWeek = sessions.filter { it.day in days }
        if (thisWeek.isEmpty()) return null

        val notes = thisWeek.sumOf { it.notes }
        val correct = thisWeek.sumOf { it.correct }
        val ms = thisWeek.sumOf { it.totalMs }
        val tried = challenges.filter { it.day in days && it.attempts > 0 }
        val passedDays = tried.filter { it.passedAt != null }.map { it.day }.toSet()
        val practisedDays = thisWeek.map { it.day }.toSet()

        val stats = buildList {
            add(ReportStat("Notes read", notes.toString(), "${ReportSupport.percent(correct, notes)}% right"))
            if (notes > 0) add(ReportStat("Per note", seconds(ms / notes), "on average"))
            add(ReportStat("Days practised", "${practisedDays.size} of ${days.size}"))
            if (tried.isNotEmpty()) add(ReportStat("Daily challenge", "${passedDays.size} of ${days.size} days", "passed"))
        }

        val bars = ReportBars(
            title = "Notes read per day",
            bars = ReportSupport.dayBars(week, { day -> thisWeek.filter { it.day == day }.sumOf { it.notes }.toDouble() }) {
                it.toInt().toString()
            },
        )

        val highlights = buildList {
            val missed = days.filter { it !in passedDays }
            if (tried.isNotEmpty() && missed.isEmpty()) add("Daily challenge passed every day")
            bestDay(thisWeek)?.let { (day, n) -> add("Most notes on ${ReportSupport.dayLabel(day)}: $n") }
        }

        return ReportSection(
            id = "piano",
            title = "Piano",
            moduleId = "music",
            headline = if (tried.isNotEmpty()) {
                "Daily challenge passed on ${passedDays.size} of ${days.size} days"
            } else {
                "$notes notes read, ${ReportSupport.percent(correct, notes)}% right"
            },
            // the challenge is the goal; plain practice has no target, so it gives no score on its own
            score = if (tried.isEmpty()) null else passedDays.size.toDouble() / days.size,
            stats = stats,
            bars = bars,
            highlights = highlights,
        )
    }

    private fun bestDay(sessions: List<PianoSession>): Pair<LocalDate, Int>? =
        sessions.groupBy { it.day }.mapValues { (_, s) -> s.sumOf { it.notes } }.maxByOrNull { it.value }?.toPair()
            ?.takeIf { sessions.map { it.day }.distinct().size > 1 }

    private fun seconds(ms: Long) = String.format(Locale.ENGLISH, "%.1f s", ms / 1000.0)
}
