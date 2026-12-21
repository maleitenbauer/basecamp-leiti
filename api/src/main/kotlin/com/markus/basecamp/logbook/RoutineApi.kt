package com.markus.basecamp.logbook

import java.time.LocalDate

/**
 * What other modules may do with Lifestyle > Routine. This is the `logbook` module's public API (Spring Modulith
 * exposes the module's base package, everything in `logbook.routine` stays internal), so a module that wants
 * "doing X counts as doing routine Y" depends on this interface and never on routine entities or services.
 *
 * Every call is scoped to [userId]; a routine of another user behaves exactly like one that doesn't exist.
 */
interface RoutineApi {

    /** The user's routines, for a "which routine does this tick off?" picker. */
    fun list(userId: Long): List<RoutineRef>

    fun find(userId: Long, routineId: Long): RoutineRef?

    /**
     * Marks the routine done on [day], like checking it off on the Routine page (a timed routine logs its target
     * minutes). Idempotent. Returns false if the routine doesn't exist (any more).
     */
    fun checkOff(userId: Long, routineId: Long, day: LocalDate): Boolean

    /** Creates a plain "every day" routine starting on [startDate], checked off rather than timed. */
    fun createDaily(userId: Long, name: String, startDate: LocalDate): RoutineRef
}

data class RoutineRef(val id: Long, val name: String)
