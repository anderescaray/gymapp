package com.kova.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.room.Room
import com.kova.app.data.local.KovaDatabase
import com.kova.app.data.repository.KovaRepository
import com.kova.app.domain.model.BodyWeight
import com.kova.app.domain.model.WeightUnit
import com.kova.app.domain.sync.KovaBackupCodec
import com.kova.app.ui.components.bodyWeightBaseline
import com.kova.app.ui.components.formatBodyWeight
import com.kova.app.ui.components.formatBodyWeightChange
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = KovaApplication::class)
class BodyWeightDataTest {
    private val app get() = RuntimeEnvironment.getApplication() as KovaApplication

    @Test
    fun upgradingFromVersion3KeepsExistingData() = runBlocking {
        fun open() = Room.databaseBuilder(app, KovaDatabase::class.java, "upgrade.db")
            .addMigrations(*KovaDatabase.MIGRATIONS).build()
        // Turn a fresh database back into what version 3 left on the phone.
        val old = open()
        KovaRepository(old, app.preferencesRepository).createRoutineDay("Empuje", "#C6F635", 4)
        old.openHelper.writableDatabase.apply {
            execSQL("DROP TABLE body_weights")
            execSQL("DELETE FROM room_master_table")
            version = 3
        }
        old.close()

        val db = open()
        val repo = KovaRepository(db, app.preferencesRepository)
        repo.saveBodyWeight(BodyWeight(20800, 80.0))
        val after = repo.buildBackupSnapshot()
        assertEquals("Empuje", after.routineDays.single().name)
        assertEquals(listOf(BodyWeight(20800, 80.0)), after.bodyWeights)
        db.close()
    }

    @Test
    fun savesOnePerDayAndSurvivesBackup() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app, KovaDatabase::class.java).build()
        val repo = KovaRepository(db, app.preferencesRepository)
        repo.saveBodyWeight(BodyWeight(20801, 79.5))
        repo.saveBodyWeight(BodyWeight(20800, 80.0))
        repo.saveBodyWeight(BodyWeight(20801, 79.2))
        val json = repo.exportBackupJson()
        repo.clearAllWorkoutAndRoutineData()
        assertTrue(repo.buildBackupSnapshot().bodyWeights.isEmpty())
        assertTrue(repo.importBackupJson(json).isSuccess)
        val restored = repo.buildBackupSnapshot()
        assertEquals(listOf(BodyWeight(20800, 80.0), BodyWeight(20801, 79.2)), restored.bodyWeights)

        val duplicated = restored.copy(bodyWeights = restored.bodyWeights + restored.bodyWeights)
        assertTrue(repo.importBackupJson(KovaBackupCodec.encode(duplicated)).isFailure)
        repo.deleteBodyWeight(20800)
        assertEquals(1, repo.buildBackupSnapshot().bodyWeights.size)
        db.close()
    }

    @Test
    fun comparesWithAboutAMonthAgo() {
        val entries = listOf(BodyWeight(100, 82.0), BodyWeight(140, 81.0), BodyWeight(160, 80.5), BodyWeight(172, 80.0))
        assertEquals(140L, bodyWeightBaseline(entries)?.dateEpochDay)
        assertEquals(160L, bodyWeightBaseline(entries.takeLast(2))?.dateEpochDay)
        assertNull(bodyWeightBaseline(entries.take(1)))
        assertEquals("78.4 kg", formatBodyWeight(78.4, WeightUnit.KG))
        assertEquals("172.8 lb", formatBodyWeight(78.4, WeightUnit.LB))
        assertEquals("−1 kg", formatBodyWeightChange(81.0, 80.0, WeightUnit.KG))
        assertEquals("+0.3 kg", formatBodyWeightChange(80.0, 80.3, WeightUnit.KG))
        assertEquals("0 kg", formatBodyWeightChange(80.0, 80.0, WeightUnit.KG))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = KovaApplication::class, qualifiers = "es-w360dp-h800dp")
class BodyWeightScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun logsWeightAndShowsChart() {
        val repo = (compose.activity.application as KovaApplication).repository
        runBlocking {
            val day = repo.createRoutineDay("Empuje", "#C6F635", 2)
            repo.createExercise(day, "Press", true)
            repo.createExercise(day, "Fondos", false)
            repo.saveBodyWeight(BodyWeight(LocalDate.now().toEpochDay() - 7, 80.0))
            repo.completeOnboarding(3)
        }
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Hoy").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Peso corporal"))
        compose.onNodeWithText("Peso corporal").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("79,4")
        compose.onNodeWithText("Guardar").performClick()
        compose.waitUntil(15000) { runBlocking { repo.buildBackupSnapshot().bodyWeights.size == 2 } }
        assertEquals(79.4, runBlocking { repo.buildBackupSnapshot() }.bodyWeights.last().weightKg, 0.001)
        compose.onNodeWithContentDescription("Gráfica de peso corporal").assertExists()
    }

    @Test
    fun routinesDoNotMentionRequiredOrOptional() {
        val repo = (compose.activity.application as KovaApplication).repository
        runBlocking {
            val day = repo.createRoutineDay("Tirón", "#C6F635", 2)
            repo.createExercise(day, "Dominadas", true)
            repo.createExercise(day, "Remo", false)
            repo.createExercise(day, "Curl", false)
            repo.completeOnboarding(3)
        }
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Rutinas").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Rutinas").performClick()
        compose.onNodeWithText("3 ejercicios").assertIsDisplayed()
        compose.onNodeWithText("Tirón").performClick()
        compose.onNodeWithText("Remo").assertExists()
        for (word in listOf("obligatori", "opcional")) {
            compose.onAllNodesWithText(word, substring = true, ignoreCase = true).assertCountEquals(0)
        }
    }
}
