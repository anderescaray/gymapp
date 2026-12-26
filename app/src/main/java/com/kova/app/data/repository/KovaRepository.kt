package com.kova.app.data.repository

import com.kova.app.tr
import androidx.room.withTransaction
import com.kova.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.kova.app.data.local.ExerciseEntity
import com.kova.app.data.local.KovaDatabase
import com.kova.app.data.local.RoutineDayEntity
import com.kova.app.data.local.UserPreferencesRepository
import com.kova.app.data.local.WorkoutSessionEntity
import com.kova.app.data.local.WorkoutSetEntity
import com.kova.app.data.local.toDomain
import com.kova.app.data.local.toEntity
import com.kova.app.domain.logic.DayGoalEvaluator
import com.kova.app.domain.logic.ExerciseLinkResolver
import com.kova.app.domain.logic.ProgressAnalyticsEngine
import com.kova.app.domain.model.AccentPalette
import com.kova.app.domain.model.BodyWeight
import com.kova.app.domain.model.Exercise
import com.kova.app.domain.model.RoutineDay
import com.kova.app.domain.model.RoutineWithExercises
import com.kova.app.domain.model.SessionWithSets
import com.kova.app.domain.model.ThemeMode
import com.kova.app.domain.model.UserPreferences
import com.kova.app.domain.model.WeightUnit
import com.kova.app.domain.model.WorkoutSession
import com.kova.app.domain.model.WorkoutSet
import com.kova.app.domain.sync.KovaBackupCodec
import com.kova.app.domain.sync.KovaBackupSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID

data class FinishedWorkoutSummary(
    val sessionId: Long,
    val routineName: String,
    val routineColorHex: String,
    val durationSeconds: Long,
    val completedExercises: Int,
    val targetExercises: Int,
    val isDayGoalMet: Boolean,
    val totalSets: Int,
    val totalVolumeKg: Double,
    val newPrExerciseNames: List<String>
)

class KovaRepository(
    private val database: KovaDatabase,
    private val preferencesRepo: UserPreferencesRepository
) {
    private val routineDao = database.routineDayDao()
    private val exerciseDao = database.exerciseDao()
    private val sessionDao = database.workoutSessionDao()
    private val setDao = database.workoutSetDao()
    private val bodyWeightDao = database.bodyWeightDao()

    val preferencesFlow: Flow<UserPreferences> = preferencesRepo.preferencesFlow

    val routinesWithExercisesFlow: Flow<List<RoutineWithExercises>> = combine(
        routineDao.observeActiveRoutines(),
        exerciseDao.observeAllActiveExercises()
    ) { routines, exercises ->
        val byRoutine = exercises.groupBy { it.routineDayId }
        routines.map { routine ->
            RoutineWithExercises(
                routine = routine.toDomain(),
                exercises = byRoutine[routine.id].orEmpty().map { it.toDomain() }
            )
        }
    }

    val allExercisesFlow: Flow<List<Exercise>> = exerciseDao.observeAllExercises()
        .map { list -> list.map { it.toDomain() } }

    val allSessionsFlow: Flow<List<WorkoutSession>> = sessionDao.observeAllSessions()
        .map { list -> list.map { it.toDomain() } }

    val allSetsFlow: Flow<List<WorkoutSet>> = setDao.observeAllSets()
        .map { list -> list.map { it.toDomain() } }

    val bodyWeightsFlow: Flow<List<BodyWeight>> = bodyWeightDao.observeAll()
        .map { list -> list.map { it.toDomain() } }

    val activeSessionWithSetsFlow: Flow<SessionWithSets?> = combine(
        sessionDao.observeActiveSession(),
        setDao.observeAllSets()
    ) { active, sets ->
        active?.let { sessionEntity ->
            SessionWithSets(
                session = sessionEntity.toDomain(),
                sets = sets.filter { it.sessionId == sessionEntity.id }.map { it.toDomain() }
            )
        }
    }

    // --- Preferences ---

    suspend fun completeOnboarding(weeklyGoalDays: Int) {
        preferencesRepo.setWeeklyGoalDays(weeklyGoalDays)
        preferencesRepo.setOnboardingCompleted(
            completed = true,
            trackingStartEpochDay = null
        )
    }

    suspend fun resetOnboardingFlag() {
        preferencesRepo.setOnboardingCompleted(completed = false)
    }

    suspend fun updateWeeklyGoal(days: Int) = preferencesRepo.setWeeklyGoalDays(days)
    suspend fun updateWeightUnit(unit: WeightUnit) = preferencesRepo.setWeightUnit(unit)
    suspend fun updateThemeMode(mode: ThemeMode) = preferencesRepo.setThemeMode(mode)
    suspend fun updateAccentPalette(palette: AccentPalette) = preferencesRepo.setAccentPalette(palette)
    suspend fun updateDefaultRestSeconds(seconds: Int) = preferencesRepo.setDefaultRestSeconds(seconds)
    suspend fun updateAutoStartRestTimer(enabled: Boolean) = preferencesRepo.setAutoStartRestTimer(enabled)
    suspend fun updateSoundAndHaptics(enabled: Boolean) = preferencesRepo.setSoundAndHapticsEnabled(enabled)

    // --- Routines & Exercises ---

    suspend fun createRoutineDay(
        name: String,
        colorHex: String,
        targetExerciseCount: Int,
        includeInRotation: Boolean = true
    ): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty())
        val existing = routineDao.getAllRoutinesOnce().filterNot { it.isArchived }
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        return routineDao.insert(
            RoutineDayEntity(
                name = trimmed,
                colorHex = colorHex,
                targetExerciseCount = targetExerciseCount.coerceAtLeast(1),
                sortOrder = nextOrder,
                includeInRotation = includeInRotation,
                isArchived = false,
                createdAtEpochMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateRoutineDay(routine: RoutineDay) {
        routineDao.update(routine.copy(name = routine.name.trim()).toEntity())
    }

    suspend fun reorderRoutines(orderedRoutineIds: List<Long>) {
        if (orderedRoutineIds.isEmpty()) return
        database.withTransaction {
            orderedRoutineIds.forEachIndexed { index, routineId ->
                routineDao.updateSortOrder(routineId, index)
            }
        }
    }

    suspend fun archiveRoutineDay(routineId: Long) {
        routineDao.archive(routineId)
    }

    suspend fun createExercise(
        routineDayId: Long,
        name: String,
        isMandatory: Boolean,
        isBodyweight: Boolean = false,
        notes: String = "",
        defaultRestSeconds: Int? = null,
        linkWithExerciseId: Long? = null
    ): Long = database.withTransaction {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty())
        val existing = exerciseDao.getExercisesForRoutineOnce(routineDayId)

        var resolvedGroupId: String? = null
        var inheritedOneRmKg: Double? = null
        var inheritedOneRmDate: Long? = null

        if (linkWithExerciseId != null) {
            val peer = exerciseDao.getById(linkWithExerciseId)
            if (peer != null && !peer.isArchived && peer.routineDayId != routineDayId) {
                val peerGroup = peer.linkedGroupId?.takeIf { it.isNotBlank() }
                val groupMembers = if (peerGroup != null) {
                    exerciseDao.getExercisesByLinkedGroup(peerGroup)
                } else {
                    listOf(peer)
                }
                val hasRoutineConflict = groupMembers.any { !it.isArchived && it.routineDayId == routineDayId }
                if (!hasRoutineConflict) {
                    val groupId = peerGroup ?: UUID.randomUUID().toString()
                    if (peerGroup == null) {
                        exerciseDao.updateLinkedGroupId(peer.id, groupId)
                    }
                    resolvedGroupId = groupId
                    val bestRm = groupMembers
                        .filter { it.manualOneRmKg != null }
                        .maxWithOrNull(
                            compareBy<ExerciseEntity> { it.manualOneRmKg ?: 0.0 }
                                .thenBy { it.manualOneRmDateEpochDay ?: Long.MIN_VALUE }
                        )
                    inheritedOneRmKg = bestRm?.manualOneRmKg
                    inheritedOneRmDate = bestRm?.manualOneRmDateEpochDay
                }
            }
        }

        val newId = exerciseDao.insert(
            ExerciseEntity(
                routineDayId = routineDayId,
                name = trimmed,
                isMandatory = isMandatory,
                isBodyweight = isBodyweight,
                notes = notes.trim(),
                defaultRestSeconds = defaultRestSeconds,
                manualOneRmKg = inheritedOneRmKg,
                manualOneRmDateEpochDay = inheritedOneRmDate,
                linkedGroupId = resolvedGroupId,
                sortOrder = existing.size,
                isArchived = false,
                createdAtEpochMillis = System.currentTimeMillis()
            )
        )
        // Ensure routine target is at least equal to mandatory count
        val routine = routineDao.getById(routineDayId)
        if (routine != null && isMandatory) {
            val mandatoryCount = existing.count { it.isMandatory } + 1
            if (routine.targetExerciseCount < mandatoryCount) {
                routineDao.update(routine.copy(targetExerciseCount = mandatoryCount))
            }
        }
        newId
    }

    suspend fun linkExercises(exerciseId: Long, targetExerciseId: Long): Boolean = database.withTransaction {
        val exA = exerciseDao.getById(exerciseId) ?: return@withTransaction false
        val exB = exerciseDao.getById(targetExerciseId) ?: return@withTransaction false
        if (exA.id == exB.id || exA.routineDayId == exB.routineDayId) return@withTransaction false

        val groupA = exA.linkedGroupId?.takeIf { it.isNotBlank() }
        val groupB = exB.linkedGroupId?.takeIf { it.isNotBlank() }
        if (groupA != null && groupA == groupB) return@withTransaction true

        val membersA = if (groupA != null) exerciseDao.getExercisesByLinkedGroup(groupA) else listOf(exA)
        val membersB = if (groupB != null) exerciseDao.getExercisesByLinkedGroup(groupB) else listOf(exB)

        val activeRoutinesA = membersA.filterNot { it.isArchived }.map { it.routineDayId }.toSet()
        val activeRoutinesB = membersB.filterNot { it.isArchived }.map { it.routineDayId }.toSet()
        if (activeRoutinesA.intersect(activeRoutinesB).isNotEmpty()) {
            return@withTransaction false
        }

        val finalGroupId = when {
            groupA != null && groupB != null -> {
                exerciseDao.replaceLinkedGroupId(oldGroupId = groupB, newGroupId = groupA)
                groupA
            }
            groupA != null -> {
                exerciseDao.updateLinkedGroupId(exB.id, groupA)
                groupA
            }
            groupB != null -> {
                exerciseDao.updateLinkedGroupId(exA.id, groupB)
                groupB
            }
            else -> {
                val created = UUID.randomUUID().toString()
                exerciseDao.updateLinkedGroupId(exA.id, created)
                exerciseDao.updateLinkedGroupId(exB.id, created)
                created
            }
        }

        // Keep manual 1RM synchronized across the newly unified group
        val allMembers = exerciseDao.getExercisesByLinkedGroup(finalGroupId)
        val bestRm = allMembers
            .filter { it.manualOneRmKg != null }
            .maxWithOrNull(
                compareBy<ExerciseEntity> { it.manualOneRmKg ?: 0.0 }
                    .thenBy { it.manualOneRmDateEpochDay ?: Long.MIN_VALUE }
            )
        if (bestRm != null) {
            exerciseDao.updateManualOneRmForGroup(
                groupId = finalGroupId,
                oneRmKg = bestRm.manualOneRmKg,
                dateEpochDay = bestRm.manualOneRmDateEpochDay
            )
        }
        true
    }

    suspend fun unlinkExercise(exerciseId: Long): Boolean = database.withTransaction {
        val ex = exerciseDao.getById(exerciseId) ?: return@withTransaction false
        val oldGroup = ex.linkedGroupId?.takeIf { it.isNotBlank() } ?: return@withTransaction false
        exerciseDao.updateLinkedGroupId(ex.id, null)
        val remaining = exerciseDao.getExercisesByLinkedGroup(oldGroup)
        if (remaining.size == 1) {
            exerciseDao.updateLinkedGroupId(remaining.first().id, null)
        }
        true
    }

    suspend fun updateExercise(exercise: Exercise) {
        exerciseDao.update(exercise.copy(name = exercise.name.trim(), notes = exercise.notes.trim()).toEntity())
        val routine = routineDao.getById(exercise.routineDayId)
        if (routine != null) {
            val mandatoryCount = exerciseDao.getExercisesForRoutineOnce(exercise.routineDayId).count { it.isMandatory }
            if (routine.targetExerciseCount < mandatoryCount) {
                routineDao.update(routine.copy(targetExerciseCount = mandatoryCount))
            }
        }
    }

    suspend fun updateExerciseManualOneRm(
        exerciseId: Long,
        oneRmKg: Double?,
        dateEpochDay: Long? = LocalDate.now().toEpochDay()
    ) = database.withTransaction {
        val sanitized = oneRmKg?.takeIf { it.isFinite() && it > 0.0 }?.coerceAtMost(2000.0)
        val effectiveDate = if (sanitized != null) (dateEpochDay ?: LocalDate.now().toEpochDay()) else null
        val exercise = exerciseDao.getById(exerciseId)
        val groupId = exercise?.linkedGroupId?.takeIf { it.isNotBlank() }
        if (groupId != null) {
            exerciseDao.updateManualOneRmForGroup(
                groupId = groupId,
                oneRmKg = sanitized,
                dateEpochDay = effectiveDate
            )
        } else {
            exerciseDao.updateManualOneRm(
                exerciseId = exerciseId,
                oneRmKg = sanitized,
                dateEpochDay = effectiveDate
            )
        }
    }

    suspend fun archiveExercise(exerciseId: Long) {
        exerciseDao.archive(exerciseId)
    }

    // --- Active Workout Session ---

    suspend fun startOrResumeWorkout(routineDayId: Long): Long = database.withTransaction {
        val existingActive = sessionDao.getActiveSessionOnce()
        if (existingActive != null) {
            return@withTransaction existingActive.id
        }
        val routine = routineDao.getById(routineDayId)
            ?: throw IllegalArgumentException(tr("Routine not found ($routineDayId)", "Rutina no encontrada ($routineDayId)"))
        val exercises = exerciseDao.getExercisesForRoutineOnce(routineDayId)
        val mandatoryCount = exercises.count { it.isMandatory }
        val effectiveTarget = maxOf(routine.targetExerciseCount, mandatoryCount)

        sessionDao.insert(
            WorkoutSessionEntity(
                routineDayId = routine.id,
                routineDayNameSnapshot = routine.name,
                routineColorHexSnapshot = routine.colorHex,
                dateEpochDay = LocalDate.now().toEpochDay(),
                startedAtEpochMillis = System.currentTimeMillis(),
                finishedAtEpochMillis = null,
                targetExerciseCountSnapshot = effectiveTarget,
                mandatoryCountSnapshot = mandatoryCount,
                completedExerciseCount = 0,
                allMandatoryCompleted = false,
                isDayGoalMet = false,
                sessionNote = ""
            )
        )
    }

    suspend fun addSetToSession(
        sessionId: Long,
        exercise: Exercise,
        weightKg: Double,
        reps: Int,
        isCompleted: Boolean = false
    ): Long = database.withTransaction {
        val existingForExercise = setDao.getSetsForSessionOnce(sessionId)
            .filter { it.exerciseId == exercise.id }
        val nextIndex = (existingForExercise.maxOfOrNull { it.setIndex } ?: 0) + 1
        setDao.insert(
            WorkoutSetEntity(
                sessionId = sessionId,
                exerciseId = exercise.id,
                exerciseNameSnapshot = exercise.name,
                isMandatorySnapshot = exercise.isMandatory,
                isBodyweightSnapshot = exercise.isBodyweight,
                setIndex = nextIndex,
                weightKg = weightKg.coerceAtLeast(0.0),
                reps = reps.coerceAtLeast(0),
                isCompleted = isCompleted,
                completedAtEpochMillis = if (isCompleted) System.currentTimeMillis() else null
            )
        )
    }

    suspend fun copyPreviousSetsToSession(
        sessionId: Long,
        exercise: Exercise,
        previousSets: List<WorkoutSet>
    ) = database.withTransaction {
        if (previousSets.isEmpty()) return@withTransaction
        val existing = setDao.getSetsForSessionOnce(sessionId)
            .filter { it.exerciseId == exercise.id }
        var nextIndex = (existing.maxOfOrNull { it.setIndex } ?: 0) + 1
        val newEntities = previousSets.sortedBy { it.setIndex }.map { prev ->
            WorkoutSetEntity(
                sessionId = sessionId,
                exerciseId = exercise.id,
                exerciseNameSnapshot = exercise.name,
                isMandatorySnapshot = exercise.isMandatory,
                isBodyweightSnapshot = exercise.isBodyweight,
                setIndex = nextIndex++,
                weightKg = prev.weightKg,
                reps = prev.reps,
                isCompleted = false,
                completedAtEpochMillis = null
            )
        }
        setDao.insertAll(newEntities)
    }

    suspend fun updateWorkoutSet(set: WorkoutSet) {
        val completedMillis = if (set.isCompleted) {
            set.completedAtEpochMillis ?: System.currentTimeMillis()
        } else null
        setDao.update(
            set.copy(
                weightKg = set.weightKg.coerceAtLeast(0.0),
                reps = set.reps.coerceAtLeast(0),
                completedAtEpochMillis = completedMillis
            ).toEntity()
        )
    }

    suspend fun deleteWorkoutSet(setId: Long, sessionId: Long, exerciseId: Long?) = database.withTransaction {
        setDao.deleteById(setId)
        if (exerciseId != null) {
            val remaining = setDao.getSetsForSessionOnce(sessionId)
                .filter { it.exerciseId == exerciseId }
                .sortedBy { it.setIndex }
            remaining.forEachIndexed { idx, entity ->
                if (entity.setIndex != idx + 1) {
                    setDao.update(entity.copy(setIndex = idx + 1))
                }
            }
        }
    }

    suspend fun finishActiveSession(
        sessionId: Long,
        sessionNote: String = ""
    ): FinishedWorkoutSummary? = database.withTransaction {
        val sessionEntity = sessionDao.getById(sessionId) ?: return@withTransaction null
        // Drop uncompleted draft rows so history and analytics stay spotless
        setDao.deleteIncompleteForSession(sessionId)
        val completedSets = setDao.getSetsForSessionOnce(sessionId).map { it.toDomain() }
        if (completedSets.isEmpty()) {
            sessionDao.deleteById(sessionId)
            return@withTransaction null
        }

        val routineExercises = sessionEntity.routineDayId?.let {
            exerciseDao.getExercisesForRoutineOnce(it).map { e -> e.toDomain() }
        }.orEmpty()

        val evaluation = DayGoalEvaluator.evaluate(
            routineExercises = routineExercises,
            targetExerciseCount = sessionEntity.targetExerciseCountSnapshot,
            sessionSets = completedSets
        )

        val now = System.currentTimeMillis()
        val updated = sessionEntity.copy(
            finishedAtEpochMillis = now,
            targetExerciseCountSnapshot = evaluation.targetCount,
            mandatoryCountSnapshot = evaluation.mandatoryTotal,
            completedExerciseCount = evaluation.totalCompleted,
            allMandatoryCompleted = evaluation.mandatoryRemaining == 0,
            isDayGoalMet = evaluation.isComplete,
            sessionNote = sessionNote.trim()
        )
        sessionDao.update(updated)

        // Identify PRs achieved during this session (accounting for linked exercises across routines)
        val allExercises = exerciseDao.getAllExercisesOnce().map { it.toDomain() }
        val allPriorSets = setDao.getAllSetsOnce()
            .filter { it.sessionId != sessionId && it.isCompleted && it.reps > 0 }
            .map { it.toDomain() }
            .groupBy { it.exerciseId }

        val prNames = mutableListOf<String>()
        completedSets.groupBy { it.exerciseId }.forEach { (exId, exSets) ->
            if (exId == null) return@forEach
            val equivalentIds = ExerciseLinkResolver.equivalentExerciseIds(exId, allExercises)
            val prior = equivalentIds.flatMap { id -> allPriorSets[id].orEmpty() }
            if (prior.isNotEmpty()) {
                val achievedPr = exSets.any { s ->
                    ProgressAnalyticsEngine.isSetNewPr(
                        weightKg = s.weightKg,
                        reps = s.reps,
                        isBodyweight = s.isBodyweightSnapshot,
                        historicalSets = prior
                    )
                }
                if (achievedPr) {
                    prNames += exSets.first().exerciseNameSnapshot
                }
            }
        }

        val durationSec = ((now - sessionEntity.startedAtEpochMillis) / 1000L).coerceAtLeast(1L)
        FinishedWorkoutSummary(
            sessionId = sessionId,
            routineName = sessionEntity.routineDayNameSnapshot,
            routineColorHex = sessionEntity.routineColorHexSnapshot,
            durationSeconds = durationSec,
            completedExercises = evaluation.totalCompleted,
            targetExercises = evaluation.targetCount,
            isDayGoalMet = evaluation.isComplete,
            totalSets = completedSets.size,
            totalVolumeKg = completedSets.sumOf { it.weightKg * it.reps },
            newPrExerciseNames = prNames.distinct()
        )
    }

    suspend fun discardActiveSession(sessionId: Long) {
        sessionDao.deleteById(sessionId)
    }

    suspend fun deleteFinishedSession(sessionId: Long) {
        sessionDao.deleteById(sessionId)
    }

    // --- Body Weight ---

    suspend fun saveBodyWeight(entry: BodyWeight) = bodyWeightDao.insert(entry.toEntity())

    suspend fun deleteBodyWeight(dateEpochDay: Long) = bodyWeightDao.deleteByDate(dateEpochDay)

    // --- Backup & Demo Data ---

    suspend fun buildBackupSnapshot(): KovaBackupSnapshot = database.withTransaction {
        val prefs = preferencesRepo.getCurrentPreferences()
        val routines = routineDao.getAllRoutinesOnce().map { it.toDomain() }
        val exercises = exerciseDao.getAllExercisesOnce().map { it.toDomain() }
        val sessions = sessionDao.getAllSessionsOnce().map { it.toDomain() }
        val sets = setDao.getAllSetsOnce().map { it.toDomain() }
        KovaBackupSnapshot(
            appVersion = BuildConfig.VERSION_NAME,
            exportedAtEpochMillis = System.currentTimeMillis(),
            preferences = prefs,
            routineDays = routines,
            exercises = exercises,
            workoutSessions = sessions,
            workoutSets = sets,
            bodyWeights = bodyWeightDao.getAllOnce().map { it.toDomain() }
        )
    }

    suspend fun exportBackupJson(): String {
        val snapshot = buildBackupSnapshot()
        return withContext(Dispatchers.Default) { KovaBackupCodec.encode(snapshot) }
    }

    suspend fun markBackupExported() = preferencesRepo.setLastBackupTimestamp(System.currentTimeMillis())

    suspend fun importBackupJson(json: String): Result<Unit> {
        val decoded = withContext(Dispatchers.Default) { KovaBackupCodec.decode(json) }
        return restoreBackup(decoded.getOrElse { return Result.failure(it) })
    }

    internal suspend fun restoreBackup(snapshot: KovaBackupSnapshot): Result<Unit> {
        return runCatching {
            withContext(Dispatchers.Default) { KovaBackupCodec.validateForRestore(snapshot) }
            database.withTransaction {
                bodyWeightDao.deleteAll()
                setDao.deleteAll()
                sessionDao.deleteAll()
                exerciseDao.deleteAll()
                routineDao.deleteAll()

                routineDao.insertAll(snapshot.routineDays.map { it.toEntity() })
                exerciseDao.insertAll(snapshot.exercises.map { it.toEntity() })
                sessionDao.insertAll(snapshot.workoutSessions.map { it.toEntity() })
                setDao.insertAll(snapshot.workoutSets.map { it.toEntity() })
                bodyWeightDao.insertAll(snapshot.bodyWeights.map { it.toEntity() })
                // Roll back Room if writing the preferences fails.
                preferencesRepo.restorePreferences(snapshot.preferences)
            }
        }
    }

    suspend fun clearAllWorkoutAndRoutineData() {
        database.withTransaction {
            bodyWeightDao.deleteAll()
            setDao.deleteAll()
            sessionDao.deleteAll()
            exerciseDao.deleteAll()
            routineDao.deleteAll()
        }
        preferencesRepo.setTrackingStartEpochDay(LocalDate.now().toEpochDay())
    }
}
