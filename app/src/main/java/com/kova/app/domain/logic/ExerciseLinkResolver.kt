package com.kova.app.domain.logic

import com.kova.app.domain.model.Exercise
import com.kova.app.domain.model.RoutineDay

/**
 * Deduplicated candidate representing an existing exercise (or linked group of exercises)
 * from other routine days that can be linked with an exercise in a target routine.
 */
data class LinkableExerciseOption(
    val representativeExercise: Exercise,
    val memberExercises: List<Exercise>,
    val routines: List<RoutineDay>
)

object ExerciseLinkResolver {

    /**
     * Returns all exercise IDs (active AND archived) that share the same linkedGroupId as
     * [exerciseId], so charts, PR detection, and "last session" lookup always reflect the
     * unified history across routines.
     */
    fun equivalentExerciseIds(
        exerciseId: Long,
        allExercises: List<Exercise>
    ): Set<Long> {
        val target = allExercises.firstOrNull { it.id == exerciseId }
        val groupId = target?.linkedGroupId?.takeIf { it.isNotBlank() }
            ?: return setOf(exerciseId)
        val matched = allExercises
            .asSequence()
            .filter { it.linkedGroupId == groupId }
            .map { it.id }
            .toSet()
        return if (matched.isEmpty()) setOf(exerciseId) else matched + exerciseId
    }

    /**
     * Returns active peer exercises in OTHER routines linked to [exercise].
     */
    fun linkedActivePeers(
        exercise: Exercise,
        allActiveExercises: List<Exercise>
    ): List<Exercise> {
        val groupId = exercise.linkedGroupId?.takeIf { it.isNotBlank() } ?: return emptyList()
        return allActiveExercises.filter {
            !it.isArchived && it.id != exercise.id && it.linkedGroupId == groupId
        }
    }

    /**
     * Returns deduplicated linkable exercise options when linking an EXISTING [exercise]
     * with an exercise from another routine.
     * Enforces the invariant that a linked group never contains two active exercises
     * from the same routine day.
     */
    fun linkableOptionsForExisting(
        exercise: Exercise,
        allActiveExercises: List<Exercise>,
        routinesById: Map<Long, RoutineDay>
    ): List<LinkableExerciseOption> {
        val active = allActiveExercises.filterNot { it.isArchived }
        val currentGroupId = exercise.linkedGroupId?.takeIf { it.isNotBlank() }
        val currentGroupRoutineIds: Set<Long> = if (currentGroupId != null) {
            active.filter { it.linkedGroupId == currentGroupId }.map { it.routineDayId }.toSet()
        } else {
            setOf(exercise.routineDayId)
        }

        val grouped = active
            .filter { it.id != exercise.id && (currentGroupId == null || it.linkedGroupId != currentGroupId) }
            .groupBy { it.linkedGroupId?.takeIf { g -> g.isNotBlank() } ?: "solo_${it.id}" }

        return grouped.values
            .filter { members ->
                // No overlap between candidate group's routines and current group's routines
                members.none { it.routineDayId in currentGroupRoutineIds }
            }
            .mapNotNull { members ->
                val sortedMembers = members.sortedWith(
                    compareBy<Exercise> { routinesById[it.routineDayId]?.sortOrder ?: Int.MAX_VALUE }
                        .thenBy { it.id }
                )
                val routines = sortedMembers.mapNotNull { routinesById[it.routineDayId] }.distinctBy { it.id }
                if (routines.isEmpty()) return@mapNotNull null
                LinkableExerciseOption(
                    representativeExercise = sortedMembers.first(),
                    memberExercises = sortedMembers,
                    routines = routines
                )
            }
            .sortedWith(
                compareBy<LinkableExerciseOption> { it.routines.firstOrNull()?.sortOrder ?: Int.MAX_VALUE }
                    .thenBy { it.representativeExercise.name.lowercase() }
            )
    }

    /**
     * Returns deduplicated linkable exercise options from OTHER routines when CREATING
     * a new exercise inside [targetRoutineDayId].
     */
    fun linkableOptionsForNew(
        targetRoutineDayId: Long,
        allActiveExercises: List<Exercise>,
        routinesById: Map<Long, RoutineDay>
    ): List<LinkableExerciseOption> {
        val active = allActiveExercises.filterNot { it.isArchived }
        val grouped = active.groupBy { it.linkedGroupId?.takeIf { g -> g.isNotBlank() } ?: "solo_${it.id}" }

        return grouped.values
            .filter { members -> members.none { it.routineDayId == targetRoutineDayId } }
            .mapNotNull { members ->
                val sortedMembers = members.sortedWith(
                    compareBy<Exercise> { routinesById[it.routineDayId]?.sortOrder ?: Int.MAX_VALUE }
                        .thenBy { it.id }
                )
                val routines = sortedMembers.mapNotNull { routinesById[it.routineDayId] }.distinctBy { it.id }
                if (routines.isEmpty()) return@mapNotNull null
                LinkableExerciseOption(
                    representativeExercise = sortedMembers.first(),
                    memberExercises = sortedMembers,
                    routines = routines
                )
            }
            .sortedWith(
                compareBy<LinkableExerciseOption> { it.routines.firstOrNull()?.sortOrder ?: Int.MAX_VALUE }
                    .thenBy { it.representativeExercise.name.lowercase() }
            )
    }
}
