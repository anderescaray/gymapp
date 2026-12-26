package com.kova.app.ui.state

import com.kova.app.tr
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kova.app.data.repository.FinishedWorkoutSummary
import com.kova.app.data.repository.KovaRepository
import com.kova.app.domain.logic.CalendarEvaluator
import com.kova.app.domain.logic.ExerciseLinkResolver
import com.kova.app.domain.logic.LinkableExerciseOption
import com.kova.app.domain.logic.ProgressAnalyticsEngine
import com.kova.app.domain.logic.RoutineSuggester
import com.kova.app.domain.model.AccentPalette
import com.kova.app.domain.model.BodyWeight
import com.kova.app.domain.model.CalendarWeekSummary
import com.kova.app.domain.model.Exercise
import com.kova.app.domain.model.ExerciseAnalytics
import com.kova.app.domain.model.RoutineDay
import com.kova.app.domain.model.RoutineWithExercises
import com.kova.app.domain.model.SessionWithSets
import com.kova.app.domain.model.ThemeMode
import com.kova.app.domain.model.UserPreferences
import com.kova.app.domain.model.WeightUnit
import com.kova.app.domain.model.WorkoutSession
import com.kova.app.domain.model.WorkoutSet
import com.kova.app.domain.sync.CloudSyncProvider
import com.kova.app.domain.sync.CloudSyncStatus
import com.kova.app.domain.sync.KovaBackupSnapshot
import com.kova.app.domain.sync.KovaBackupCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class KovaUiState(
    val isLoading: Boolean = true,
    val preferences: UserPreferences = UserPreferences(),
    val routines: List<RoutineWithExercises> = emptyList(),
    val allExercises: List<Exercise> = emptyList(),
    val allSessions: List<WorkoutSession> = emptyList(),
    val allSets: List<WorkoutSet> = emptyList(),
    val bodyWeights: List<BodyWeight> = emptyList(),
    val activeSession: SessionWithSets? = null,
    val suggestedRoutine: RoutineDay? = null,
    val currentWeekSummary: CalendarWeekSummary? = null,
    val weeklyStreak: Int = 0,
    val thisMonthWorkoutCount: Int = 0,
    val cloudSyncStatus: CloudSyncStatus = CloudSyncStatus.ReadyToConfigure
) {
    // Share indexes across all exercises shown in this snapshot. No allocation on unused screens.
    internal val sessionsById by lazy { allSessions.associateBy { it.id } }
    private val completedByExercise by lazy {
        allSets.asSequence().filter { it.isCompleted && it.reps > 0 }.groupBy { it.exerciseId }
    }

    internal fun completedSets(ids: Set<Long>): List<WorkoutSet> =
        if (ids.size == 1) completedByExercise[ids.first()].orEmpty()
        else ids.flatMap { completedByExercise[it].orEmpty() }
            .sortedWith(compareBy<WorkoutSet> { it.sessionId }.thenBy { it.setIndex }.thenBy { it.id })
}

class KovaViewModel(
    private val repository: KovaRepository,
    val restTimerManager: RestTimerManager,
    private val cloudSyncProvider: CloudSyncProvider
) : ViewModel() {

    val restTimerState: StateFlow<RestTimerState> = restTimerManager.state

    private val _finishedSummary = MutableStateFlow<FinishedWorkoutSummary?>(null)
    val finishedSummary: StateFlow<FinishedWorkoutSummary?> = _finishedSummary.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _livePrExerciseIds = MutableStateFlow<Set<Long>>(emptySet())
    val livePrExerciseIds: StateFlow<Set<Long>> = _livePrExerciseIds.asStateFlow()

    init {
        viewModelScope.launch {
            repository.preferencesFlow.collect { prefs ->
                restTimerManager.setSoundAndHapticsEnabled(prefs.soundAndHapticsEnabled)
                restTimerManager.setAccentColor(prefs.accentPalette.previewHexDark.toInt())
            }
        }
    }

    val uiState: StateFlow<KovaUiState> = combine(
        repository.preferencesFlow,
        repository.routinesWithExercisesFlow,
        repository.allExercisesFlow,
        repository.allSessionsFlow,
        repository.allSetsFlow,
        cloudSyncProvider.status,
        repository.bodyWeightsFlow
    ) { values ->
        val prefs = values[0] as UserPreferences
        @Suppress("UNCHECKED_CAST")
        val routines = values[1] as List<RoutineWithExercises>
        @Suppress("UNCHECKED_CAST")
        val allExercises = values[2] as List<Exercise>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[3] as List<WorkoutSession>
        @Suppress("UNCHECKED_CAST")
        val sets = values[4] as List<WorkoutSet>
        // Both lists are already ordered by Room. Avoid a second full history query per edit.
        val activeSession = sessions.firstOrNull { it.isActive }?.let { active ->
            SessionWithSets(session = active, sets = sets.filter { it.sessionId == active.id })
        }
        val syncStatus = values[5] as CloudSyncStatus
        @Suppress("UNCHECKED_CAST")
        val bodyWeights = values[6] as List<BodyWeight>

        val today = LocalDate.now()
        val trackingStart = LocalDate.ofEpochDay(prefs.trackingStartEpochDay)
        val finishedSessions = sessions.filter { !it.isActive }
        val suggested = RoutineSuggester.suggestNextRoutine(
            routines = routines.map { it.routine },
            finishedSessions = finishedSessions
        )
        val currentWeek = CalendarEvaluator.evaluateCurrentWeek(
            finishedSessions = finishedSessions,
            weeklyGoal = prefs.weeklyGoalDays,
            trackingStartDate = trackingStart,
            today = today
        )
        val streak = CalendarEvaluator.calculateWeeklyStreak(
            finishedSessions = finishedSessions,
            weeklyGoal = prefs.weeklyGoalDays,
            trackingStartDate = trackingStart,
            today = today
        )
        val monthCount = CalendarEvaluator.countWorkoutsInMonth(
            month = YearMonth.from(today),
            finishedSessions = finishedSessions
        )

        KovaUiState(
            isLoading = false,
            preferences = prefs,
            routines = routines,
            allExercises = allExercises,
            allSessions = sessions,
            allSets = sets,
            bodyWeights = bodyWeights,
            activeSession = activeSession,
            suggestedRoutine = suggested,
            currentWeekSummary = currentWeek,
            weeklyStreak = streak,
            thisMonthWorkoutCount = monthCount,
            cloudSyncStatus = syncStatus
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = KovaUiState(isLoading = true)
    )

    // --- Derived Analytics & Helpers ---

    fun getExerciseAnalytics(exerciseId: Long): ExerciseAnalytics {
        val state = uiState.value
        val exercise = state.allExercises.firstOrNull { it.id == exerciseId }
        val equivalentIds = ExerciseLinkResolver.equivalentExerciseIds(exerciseId, state.allExercises)
        val sessionsById = state.sessionsById
        val setsBySession = state.completedSets(equivalentIds)
            .groupBy { it.sessionId }

        val pairs = setsBySession.mapNotNull { (sessionId, sets) ->
            val session = sessionsById[sessionId] ?: return@mapNotNull null
            if (session.isActive) return@mapNotNull null
            session to sets
        }

        val isBw = exercise?.isBodyweight
            ?: state.allSets.firstOrNull { it.exerciseId != null && it.exerciseId in equivalentIds }?.isBodyweightSnapshot
            ?: false

        return ProgressAnalyticsEngine.analyzeExercise(
            sessionsWithSets = pairs,
            isBodyweightExercise = isBw,
            unit = state.preferences.weightUnit
        )
    }

    fun getLastSessionSetsForExercise(exerciseId: Long, excludeSessionId: Long? = null): List<WorkoutSet> {
        val state = uiState.value
        val equivalentIds = ExerciseLinkResolver.equivalentExerciseIds(exerciseId, state.allExercises)
        val sessionsById = state.sessionsById
        val candidateSessions = state.completedSets(equivalentIds)
            .filter { it.sessionId != excludeSessionId }
            .groupBy { it.sessionId }
            .mapNotNull { (sId, sets) ->
                val session = sessionsById[sId] ?: return@mapNotNull null
                if (session.isActive) return@mapNotNull null
                session to sets.sortedBy { it.setIndex }
            }
            .maxWithOrNull(
                compareBy<Pair<WorkoutSession, List<WorkoutSet>>> { it.first.dateEpochDay }
                    .thenBy { it.first.finishedAtEpochMillis ?: it.first.startedAtEpochMillis }
                    .thenBy { it.first.id }
            )
        return candidateSessions?.second.orEmpty()
    }

    fun getLinkedPeers(exercise: Exercise): List<Pair<Exercise, RoutineDay>> {
        val state = uiState.value
        val routinesById = state.routines.associate { it.routine.id to it.routine }
        val activeExercises = state.routines.flatMap { it.activeExercises }
        return ExerciseLinkResolver.linkedActivePeers(exercise, activeExercises)
            .mapNotNull { peer ->
                val routine = routinesById[peer.routineDayId] ?: return@mapNotNull null
                peer to routine
            }
            .sortedWith(compareBy<Pair<Exercise, RoutineDay>> { it.second.sortOrder }.thenBy { it.second.id })
    }

    fun getLinkableOptionsForExisting(exercise: Exercise): List<LinkableExerciseOption> {
        val state = uiState.value
        val routinesById = state.routines.associate { it.routine.id to it.routine }
        val activeExercises = state.routines.flatMap { it.activeExercises }
        return ExerciseLinkResolver.linkableOptionsForExisting(exercise, activeExercises, routinesById)
    }

    fun getLinkableOptionsForNew(targetRoutineDayId: Long): List<LinkableExerciseOption> {
        val state = uiState.value
        val routinesById = state.routines.associate { it.routine.id to it.routine }
        val activeExercises = state.routines.flatMap { it.activeExercises }
        return ExerciseLinkResolver.linkableOptionsForNew(targetRoutineDayId, activeExercises, routinesById)
    }

    fun getSetsForSession(sessionId: Long): List<WorkoutSet> {
        return uiState.value.allSets
            .filter { it.sessionId == sessionId }
            .sortedWith(compareBy<WorkoutSet> { it.exerciseId ?: Long.MAX_VALUE }.thenBy { it.setIndex })
    }

    // --- Onboarding & Preferences ---

    fun completeOnboarding(weeklyGoalDays: Int) {
        viewModelScope.launch {
            repository.completeOnboarding(weeklyGoalDays)
        }
    }

    fun reopenOnboarding() {
        viewModelScope.launch {
            repository.resetOnboardingFlag()
        }
    }

    fun updateWeeklyGoal(days: Int) = viewModelScope.launch { repository.updateWeeklyGoal(days) }
    fun updateWeightUnit(unit: WeightUnit) = viewModelScope.launch { repository.updateWeightUnit(unit) }
    fun updateThemeMode(mode: ThemeMode) = viewModelScope.launch { repository.updateThemeMode(mode) }
    fun updateAccentPalette(palette: AccentPalette) = viewModelScope.launch { repository.updateAccentPalette(palette) }
    fun updateDefaultRestSeconds(seconds: Int) = viewModelScope.launch { repository.updateDefaultRestSeconds(seconds) }
    fun updateAutoStartRestTimer(enabled: Boolean) = viewModelScope.launch { repository.updateAutoStartRestTimer(enabled) }
    fun updateSoundAndHaptics(enabled: Boolean) = viewModelScope.launch { repository.updateSoundAndHaptics(enabled) }

    // --- Routines & Exercises ---

    fun createRoutineDay(
        name: String,
        colorHex: String,
        targetExerciseCount: Int,
        includeInRotation: Boolean = true,
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.createRoutineDay(name, colorHex, targetExerciseCount, includeInRotation)
            }.onSuccess { id ->
                onCreated(id)
            }
        }
    }

    fun updateRoutineDay(routine: RoutineDay) {
        viewModelScope.launch { repository.updateRoutineDay(routine) }
    }

    fun reorderRoutines(orderedRoutineIds: List<Long>) {
        viewModelScope.launch { repository.reorderRoutines(orderedRoutineIds) }
    }

    fun archiveRoutineDay(routineId: Long) {
        viewModelScope.launch {
            repository.archiveRoutineDay(routineId)
            showMessage(tr("Routine day removed", "Día de rutina eliminado"))
        }
    }

    fun createExercise(
        routineDayId: Long,
        name: String,
        isMandatory: Boolean,
        defaultRestSeconds: Int? = null,
        linkWithExerciseId: Long? = null,
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.createExercise(
                    routineDayId = routineDayId,
                    name = name,
                    isMandatory = isMandatory,
                    isBodyweight = false,
                    notes = "",
                    defaultRestSeconds = defaultRestSeconds,
                    linkWithExerciseId = linkWithExerciseId
                )
            }.onSuccess { id ->
                if (linkWithExerciseId != null) {
                    showMessage(tr("Exercise added and linked to shared progress", "Ejercicio añadido y unido · gráfica compartida"))
                }
                onCreated(id)
            }
        }
    }

    fun linkExercises(exerciseId: Long, targetExerciseId: Long) {
        viewModelScope.launch {
            val ok = repository.linkExercises(exerciseId, targetExerciseId)
            if (ok) {
                showMessage(tr("Exercises linked · charts and weights are now shared", "Ejercicios unidos · ahora comparten gráfica y pesos"))
            } else {
                showMessage(tr("Could not link these exercises", "No se pudieron unir esos ejercicios"))
            }
        }
    }

    fun unlinkExercise(exerciseId: Long) {
        viewModelScope.launch {
            val ok = repository.unlinkExercise(exerciseId)
            if (ok) {
                showMessage(tr("Exercise unlinked · your history is unchanged", "Ejercicio desvinculado · tus registros siguen intactos"))
            }
        }
    }

    fun updateExercise(exercise: Exercise) {
        viewModelScope.launch { repository.updateExercise(exercise) }
    }

    fun updateExerciseManualOneRm(exerciseId: Long, oneRmKg: Double?) {
        viewModelScope.launch {
            repository.updateExerciseManualOneRm(exerciseId, oneRmKg)
            showMessage(if (oneRmKg != null) tr("Actual 1RM saved", "1RM real guardada") else tr("Actual 1RM removed", "1RM real eliminada"))
        }
    }

    fun archiveExercise(exerciseId: Long) {
        viewModelScope.launch {
            repository.archiveExercise(exerciseId)
            showMessage(tr("Exercise removed from routine", "Ejercicio eliminado de la rutina"))
        }
    }

    // --- Workout Session Flow ---

    fun startWorkout(routineDayId: Long, onStarted: (Long) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.startOrResumeWorkout(routineDayId) }
                .onSuccess { id -> onStarted(id) }
                .onFailure { showMessage(tr("Could not start this workout", "No se pudo iniciar la rutina")) }
        }
    }

    fun addSet(sessionId: Long, exercise: Exercise, weightKg: Double, reps: Int) {
        viewModelScope.launch {
            repository.addSetToSession(
                sessionId = sessionId,
                exercise = exercise,
                weightKg = weightKg,
                reps = reps,
                isCompleted = false
            )
        }
    }

    fun copyLastSessionSets(sessionId: Long, exercise: Exercise) {
        val lastSets = getLastSessionSetsForExercise(exercise.id, excludeSessionId = sessionId)
        if (lastSets.isEmpty()) return
        viewModelScope.launch {
            repository.copyPreviousSetsToSession(sessionId, exercise, lastSets)
            showMessage(tr("Sets copied from last workout · ${lastSets.size}", "Copiadas ${lastSets.size} series de la última vez"))
        }
    }

    fun updateSet(set: WorkoutSet, exercise: Exercise?, justCompleted: Boolean) {
        viewModelScope.launch {
            repository.updateWorkoutSet(set)
            if (justCompleted && set.reps > 0) {
                val prefs = uiState.value.preferences
                if (prefs.autoStartRestTimer) {
                    val latestExercise = exercise?.let { ex ->
                        uiState.value.routines
                            .asSequence()
                            .flatMap { it.exercises.asSequence() }
                            .firstOrNull { it.id == ex.id }
                    } ?: exercise
                    val duration = latestExercise?.defaultRestSeconds ?: prefs.defaultRestSeconds
                    restTimerManager.start(duration, set.exerciseNameSnapshot)
                }
                // Check live PR against ALL prior completed sets (past sessions AND earlier sets in this session,
                // including all linked exercises across other routines)
                if (set.exerciseId != null) {
                    val equivalentIds = ExerciseLinkResolver.equivalentExerciseIds(
                        set.exerciseId,
                        uiState.value.allExercises
                    )
                    val pastSessionsSets = uiState.value.allSets.filter {
                        it.exerciseId != null &&
                            it.exerciseId in equivalentIds &&
                            it.sessionId != set.sessionId &&
                            it.isCompleted &&
                            it.reps > 0
                    }
                    val otherSetsIncludingToday = uiState.value.allSets.filter {
                        it.exerciseId != null &&
                            it.exerciseId in equivalentIds &&
                            it.id != set.id &&
                            it.isCompleted &&
                            it.reps > 0
                    }
                    if (pastSessionsSets.isNotEmpty() &&
                        ProgressAnalyticsEngine.isSetNewPr(set.weightKg, set.reps, set.isBodyweightSnapshot, otherSetsIncludingToday)
                    ) {
                        _livePrExerciseIds.value = _livePrExerciseIds.value + set.exerciseId
                        showMessage(tr("New personal record for ${set.exerciseNameSnapshot}!", "¡Nuevo récord personal en ${set.exerciseNameSnapshot}!"))
                    }
                }
            }
        }
    }

    fun deleteSet(set: WorkoutSet) {
        viewModelScope.launch {
            repository.deleteWorkoutSet(set.id, set.sessionId, set.exerciseId)
        }
    }

    fun finishActiveSession(sessionNote: String = "", onFinished: () -> Unit = {}) {
        val activeId = uiState.value.activeSession?.session?.id ?: return
        viewModelScope.launch {
            restTimerManager.dismiss()
            val summary = repository.finishActiveSession(activeId, sessionNote)
            _livePrExerciseIds.value = emptySet()
            _finishedSummary.value = summary
            onFinished()
        }
    }

    fun dismissFinishedSummary() {
        _finishedSummary.value = null
    }

    fun discardActiveSession(onDiscarded: () -> Unit = {}) {
        val activeId = uiState.value.activeSession?.session?.id ?: return
        viewModelScope.launch {
            restTimerManager.dismiss()
            repository.discardActiveSession(activeId)
            _livePrExerciseIds.value = emptySet()
            showMessage(tr("Workout discarded", "Entrenamiento descartado"))
            onDiscarded()
        }
    }

    fun deleteFinishedSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteFinishedSession(sessionId)
            showMessage(tr("Workout removed from history", "Sesión eliminada del historial"))
        }
    }

    // --- Body Weight ---

    fun saveBodyWeight(entry: BodyWeight) = viewModelScope.launch { repository.saveBodyWeight(entry) }
    fun deleteBodyWeight(entry: BodyWeight) = viewModelScope.launch { repository.deleteBodyWeight(entry.dateEpochDay) }

    // --- Backup, Cloud & Demo Data ---

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    suspend fun markBackupExported() = repository.markBackupExported()

    private val _pendingRestore = MutableStateFlow<KovaBackupSnapshot?>(null)
    val pendingRestore = _pendingRestore.asStateFlow()

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                KovaBackupCodec.decode(json).mapCatching { it.apply { KovaBackupCodec.validateForRestore(this) } }
            }
            result.onSuccess { _pendingRestore.value = it }
                .onFailure { showMessage(tr("Import failed: ${it.message ?: "invalid file"}", "No se pudo importar: ${it.message ?: "archivo inválido"}")) }
        }
    }

    fun cancelRestore() { _pendingRestore.value = null }

    fun confirmRestore() {
        val snapshot = _pendingRestore.value ?: return
        _pendingRestore.value = null
        viewModelScope.launch {
            val result = repository.restoreBackup(snapshot)
            if (result.isSuccess) {
                restTimerManager.dismiss()
                _livePrExerciseIds.value = emptySet()
                showMessage(tr("Backup restored", "Copia de seguridad restaurada correctamente"))
            } else {
                showMessage(tr("Import failed: ${result.exceptionOrNull()?.message ?: "invalid file"}", "No se pudo importar: ${result.exceptionOrNull()?.message ?: "archivo inválido"}"))
            }
        }
    }

    fun testGoogleDrivePreparation() {
        viewModelScope.launch {
            val snapshot = repository.buildBackupSnapshot()
            val res = cloudSyncProvider.uploadSnapshot(snapshot)
            val msg = res.exceptionOrNull()?.message
                ?: tr("Backup synced to Google Drive", "Copia sincronizada con Google Drive")
            showMessage(msg)
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            restTimerManager.dismiss()
            repository.clearAllWorkoutAndRoutineData()
            showMessage(tr("All workouts and routines deleted", "Todos los entrenamientos y rutinas borrados"))
        }
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun consumeMessage() {
        _snackbarMessage.value = null
    }

    companion object {
        fun factory(
            repository: KovaRepository,
            restTimerManager: RestTimerManager,
            cloudSyncProvider: CloudSyncProvider
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return KovaViewModel(repository, restTimerManager, cloudSyncProvider) as T
            }
        }
    }
}
