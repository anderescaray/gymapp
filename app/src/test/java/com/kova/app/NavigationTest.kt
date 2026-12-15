package com.kova.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = KovaApplication::class, qualifiers = "es-w360dp-h800dp")
class NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun opensGuideAndStartsWorkout() {
        val repo = (compose.activity.application as KovaApplication).repository
        runBlocking {
            val day = repo.createRoutineDay("Empuje", "#C6F635", 1)
            repo.createExercise(day, "Press", true)
            val press = repo.buildBackupSnapshot().exercises.single()
            repeat(7) {
                val session = repo.startOrResumeWorkout(day)
                repo.addSetToSession(session, press, 60.0 + it, 8, true)
                repo.finishActiveSession(session)
            }
            repo.completeOnboarding(3)
        }
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Empezar sesión").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Guía de Kova").performClick()
        compose.onNodeWithText("Prepara tu semana").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cerrar guía").performClick()
        compose.onNodeWithText("Calendario").performClick()
        compose.onNodeWithText("Ajustes").performClick()
        compose.onNodeWithText("Objetivo semanal").assertIsDisplayed()
        compose.onNodeWithText("English").performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Weekly goal").fetchSemanticsNodes().isNotEmpty()
        }
        compose.activity.loadAppLanguage()
        org.junit.Assert.assertEquals("en", appLocale.language)
        compose.onNodeWithText("Today").performClick()
        compose.onAllNodesWithText("Empuje").onFirst().assertIsDisplayed()
        compose.onNodeWithContentDescription("Kova guide").performClick()
        compose.onNodeWithText("Plan your week").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close guide").performClick()
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Español").performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Objetivo semanal").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Hoy").performClick()
        compose.onNodeWithContentDescription("Configurar rutina").performClick()
        compose.onNodeWithText("Press").performScrollTo().performClick()
        compose.onNodeWithText("Últimas 6").performScrollTo().performClick()
        compose.onNodeWithText("Todas").performClick()
        repeat(2) { compose.onNodeWithContentDescription("Volver").performClick() }
        compose.onNodeWithText("Empezar sesión").performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Finalizar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Finalizar").assertIsDisplayed()
    }
}
