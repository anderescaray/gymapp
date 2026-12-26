package com.kova.app

import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.kova.app.domain.model.AccentPalette
import com.kova.app.domain.model.ThemeMode
import com.kova.app.domain.model.WorkoutSession
import com.kova.app.ui.screens.CalendarScreen
import com.kova.app.ui.state.KovaUiState
import com.kova.app.ui.theme.KovaTheme
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = KovaApplication::class, qualifiers = "es-w360dp-h800dp")
class CalendarYearTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun session(id: Long, date: LocalDate) = WorkoutSession(
        id = id, routineDayId = 1, routineDayNameSnapshot = "Empuje", routineColorHexSnapshot = "#C6F635",
        dateEpochDay = date.toEpochDay(), startedAtEpochMillis = 0, finishedAtEpochMillis = 3_600_000,
        targetExerciseCountSnapshot = 5, mandatoryCountSnapshot = 4, completedExerciseCount = 5,
        allMandatoryCompleted = true, isDayGoalMet = true
    )

    @Test
    fun yearCountsUniqueDaysAndOpensTappedMonth() {
        compose.activity.selectAppLanguage(AppLanguage.SPANISH)
        val year = LocalDate.now().year
        val sessions = listOf(
            session(1, LocalDate.of(year, 1, 1)),
            session(2, LocalDate.of(year, 1, 1)),
            session(3, LocalDate.of(year, 12, 31)),
            session(4, LocalDate.of(year - 1, 12, 31))
        )
        compose.runOnUiThread {
            compose.activity.setContent {
                KovaTheme(ThemeMode.DARK, AccentPalette.VOLT) {
                    CalendarScreen(KovaUiState(allSessions = sessions), { emptyList() }, {}, {})
                }
            }
        }

        compose.onNodeWithText("Año").performClick()
        val grid = compose.onNodeWithContentDescription("Actividad de $year. Días entrenados: 2")
        grid.assertIsDisplayed()
        compose.onNodeWithContentDescription("Año anterior").performClick()
        compose.onNodeWithContentDescription("Actividad de ${year - 1}. Días entrenados: 1").assertIsDisplayed()
        compose.onNodeWithText("Volver a hoy").performClick()

        // Top-left square belongs to January; bottom-right area to December.
        grid.performTouchInput { click(Offset(2f, height * 0.3f)) }
        compose.onNodeWithText("Enero $year").assertIsDisplayed()
        compose.onNodeWithText("Año").performClick()
        grid.performTouchInput { click(Offset(width * 0.93f, height * 0.75f)) }
        compose.onNodeWithText("Diciembre $year").assertIsDisplayed()
    }
}
