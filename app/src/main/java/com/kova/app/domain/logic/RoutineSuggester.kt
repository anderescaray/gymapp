package com.kova.app.domain.logic

import com.kova.app.domain.model.RoutineDay
import com.kova.app.domain.model.WorkoutSession

object RoutineSuggester {

    /**
     * Suggests the next routine day in circular rotation (e.g. Push -> Pull -> Leg -> Push)
     * based on the most recently completed workout session that belongs to the habitual rotation.
     * Occasional / extra days (`includeInRotation == false`) never disrupt the habitual cycle.
     */
    fun suggestNextRoutine(
        routines: List<RoutineDay>,
        finishedSessions: List<WorkoutSession>
    ): RoutineDay? {
        val activeRoutines = routines
            .filterNot { it.isArchived }
            .sortedWith(compareBy<RoutineDay> { it.sortOrder }.thenBy { it.id })
        if (activeRoutines.isEmpty()) return null

        val rotationRoutines = activeRoutines.filter { it.includeInRotation }
        val pool = if (rotationRoutines.isNotEmpty()) rotationRoutines else activeRoutines
        val poolIds = pool.map { it.id }.toSet()

        val lastRotationSession = finishedSessions
            .filter { !it.isActive && it.routineDayId in poolIds }
            .maxWithOrNull(
                compareBy<WorkoutSession> { it.dateEpochDay }
                    .thenBy { it.finishedAtEpochMillis ?: it.startedAtEpochMillis }
                    .thenBy { it.id }
            ) ?: return pool.first()

        val lastIndex = pool.indexOfFirst { it.id == lastRotationSession.routineDayId }
        if (lastIndex == -1) return pool.first()

        val nextIndex = (lastIndex + 1) % pool.size
        return pool[nextIndex]
    }
}
