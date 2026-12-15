package com.kova.app

import androidx.room.Room
import com.kova.app.data.local.KovaDatabase
import com.kova.app.data.repository.KovaRepository
import com.kova.app.domain.sync.KovaBackupCodec
import com.kova.app.ui.state.KovaUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = KovaApplication::class)
class UpdateTest {
    @Test
    fun restoresHistoryAndDraftsAndRejectsBrokenReferences() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as KovaApplication
        val db = Room.inMemoryDatabaseBuilder(app, KovaDatabase::class.java).build()
        val repo = KovaRepository(db, app.preferencesRepository)
        repo.completeOnboarding(3)
        val day = repo.createRoutineDay("Empuje", "#C6F635", 1)
        repo.createExercise(day, "Press", true, notes = "Banco 2")
        val exercise = repo.buildBackupSnapshot().exercises.single()
        val session = repo.startOrResumeWorkout(day)
        repo.addSetToSession(session, exercise, 72.5, 6, true)
        repo.finishActiveSession(session, "Sesión anterior")
        val active = repo.startOrResumeWorkout(day)
        assertEquals(active, repo.startOrResumeWorkout(day))
        repo.addSetToSession(active, exercise, 75.0, 5, false)
        val before = repo.buildBackupSnapshot()
        val oldJson = KovaBackupCodec.encode(before.copy(appVersion = "1.1.0"))
        repo.clearAllWorkoutAndRoutineData()
        assertTrue(repo.importBackupJson(oldJson).isSuccess)

        val orphan = before.copy(exercises = emptyList())
        assertTrue(repo.importBackupJson(KovaBackupCodec.encode(orphan)).isFailure)
        val after = repo.buildBackupSnapshot()
        assertEquals(before.copy(exportedAtEpochMillis = after.exportedAtEpochMillis), after)
        val state = KovaUiState(allSets = after.workoutSets)
        assertEquals(72.5, state.completedSets(setOf(exercise.id)).single().weightKg, 0.0)
        db.close()
    }
}
