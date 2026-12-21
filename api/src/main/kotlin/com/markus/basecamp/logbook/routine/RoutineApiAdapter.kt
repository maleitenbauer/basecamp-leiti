package com.markus.basecamp.logbook.routine

import com.markus.basecamp.logbook.RoutineApi
import com.markus.basecamp.logbook.RoutineRef
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

/** [RoutineApi] for other modules, on top of the same service the Routine page uses. */
@Component
@Transactional
class RoutineApiAdapter(
    private val routines: RoutineRepository,
    private val service: RoutineService,
) : RoutineApi {

    @Transactional(readOnly = true)
    override fun list(userId: Long): List<RoutineRef> =
        routines.findAllByUserIdOrderByIdAsc(userId).map { RoutineRef(it.id!!, it.name) }

    @Transactional(readOnly = true)
    override fun find(userId: Long, routineId: Long): RoutineRef? =
        routines.findByIdAndUserId(routineId, userId)?.let { RoutineRef(it.id!!, it.name) }

    override fun checkOff(userId: Long, routineId: Long, day: LocalDate): Boolean {
        if (routines.findByIdAndUserId(routineId, userId) == null) return false
        service.markDone(userId, routineId, day, null)
        return true
    }

    override fun createDaily(userId: Long, name: String, startDate: LocalDate): RoutineRef {
        val id = service.create(
            userId,
            RoutineRequest(name = name, recurrence = RecurrenceRequest(unit = RecurUnit.DAY, startDate = startDate)),
        )
        return RoutineRef(id, name.trim())
    }
}
