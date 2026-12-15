package com.kova.app.domain

import com.kova.app.domain.logic.ExerciseLinkResolver
import com.kova.app.domain.logic.RoutineSuggester
import com.kova.app.domain.logic.WeightFormatter
import com.kova.app.domain.model.AccentPalette
import com.kova.app.domain.model.Exercise
import com.kova.app.domain.model.RoutineDay
import com.kova.app.domain.model.ThemeMode
import com.kova.app.domain.model.UserPreferences
import com.kova.app.domain.model.WeightUnit
import com.kova.app.domain.model.WorkoutSession
import com.kova.app.domain.model.WorkoutSet
import com.kova.app.domain.sync.KovaBackupCodec
import com.kova.app.domain.sync.KovaBackupSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RoutineSuggesterAndCodecTest {

    @Test
    fun `suggestNextRoutine cycles Push to Pull to Leg to Push`() {
        val push = RoutineDay(id = 1, name = "Push", sortOrder = 0)
        val pull = RoutineDay(id = 2, name = "Pull", sortOrder = 1)
        val leg = RoutineDay(id = 3, name = "Leg", sortOrder = 2)
        val all = listOf(push, pull, leg)

        assertEquals(push, RoutineSuggester.suggestNextRoutine(all, emptyList()))

        val afterPush = listOf(
            WorkoutSession(
                id = 10, routineDayId = 1, routineDayNameSnapshot = "Push",
                routineColorHexSnapshot = "#C6F635",
                dateEpochDay = LocalDate.of(2026, 11, 20).toEpochDay(),
                startedAtEpochMillis = 1000L, finishedAtEpochMillis = 2000L,
                targetExerciseCountSnapshot = 5, mandatoryCountSnapshot = 4
            )
        )
        assertEquals(pull, RoutineSuggester.suggestNextRoutine(all, afterPush))

        val afterLeg = afterPush + WorkoutSession(
            id = 11, routineDayId = 3, routineDayNameSnapshot = "Leg",
            routineColorHexSnapshot = "#FF6B4A",
            dateEpochDay = LocalDate.of(2026, 11, 22).toEpochDay(),
            startedAtEpochMillis = 3000L, finishedAtEpochMillis = 4000L,
            targetExerciseCountSnapshot = 4, mandatoryCountSnapshot = 3
        )
        assertEquals(push, RoutineSuggester.suggestNextRoutine(all, afterLeg))
    }

    @Test
    fun `weight formatter formats kg, lb, and bodyweight cleanly`() {
        assertEquals("70 kg", WeightFormatter.formatWeight(70.0, WeightUnit.KG, false))
        assertEquals("72.5 kg", WeightFormatter.formatWeight(72.5, WeightUnit.KG, false))
        assertEquals("BW", WeightFormatter.formatWeight(0.0, WeightUnit.KG, true))
        assertEquals("BW +10 kg", WeightFormatter.formatWeight(10.0, WeightUnit.KG, true))
        assertEquals(72.5, WeightFormatter.stepWeightKg(70.0, +1, WeightUnit.KG), 0.01)
        assertEquals(0.0, WeightFormatter.stepWeightKg(1.0, -1, WeightUnit.KG), 0.01)
    }

    @Test
    fun `backup codec round-trips full snapshot without data loss`() {
        val original = KovaBackupSnapshot(
            exportedAtEpochMillis = 1795460000000L,
            preferences = UserPreferences(
                hasCompletedOnboarding = true,
                trackingStartEpochDay = 20700L,
                weeklyGoalDays = 4,
                weightUnit = WeightUnit.KG,
                themeMode = ThemeMode.DARK,
                accentPalette = AccentPalette.CORAL,
                defaultRestSeconds = 120,
                autoStartRestTimer = true,
                soundAndHapticsEnabled = false
            ),
            routineDays = listOf(
                RoutineDay(id = 1, name = "Push", colorHex = "#C6F635", targetExerciseCount = 5, sortOrder = 0)
            ),
            exercises = listOf(
                Exercise(
                    id = 10, routineDayId = 1, name = "Press banca",
                    isMandatory = true, isBodyweight = false, notes = "Agarre ancho", defaultRestSeconds = 120
                )
            ),
            workoutSessions = listOf(
                WorkoutSession(
                    id = 100, routineDayId = 1, routineDayNameSnapshot = "Push",
                    routineColorHexSnapshot = "#C6F635", dateEpochDay = 20750L,
                    startedAtEpochMillis = 1000L, finishedAtEpochMillis = 4000L,
                    targetExerciseCountSnapshot = 5, mandatoryCountSnapshot = 4,
                    completedExerciseCount = 5, allMandatoryCompleted = true, isDayGoalMet = true
                )
            ),
            workoutSets = listOf(
                WorkoutSet(
                    id = 1000, sessionId = 100, exerciseId = 10,
                    exerciseNameSnapshot = "Press banca", isMandatorySnapshot = true,
                    isBodyweightSnapshot = false, setIndex = 1, weightKg = 75.0, reps = 6,
                    isCompleted = true, completedAtEpochMillis = 2500L
                )
            )
        )

        val encoded = KovaBackupCodec.encode(original)
        val decoded = KovaBackupCodec.decode(encoded)

        assertTrue(decoded.isSuccess)
        val restored = decoded.getOrThrow()
        assertEquals(original.preferences.weeklyGoalDays, restored.preferences.weeklyGoalDays)
        assertEquals(original.preferences.accentPalette, restored.preferences.accentPalette)
        assertEquals(original.preferences.themeMode, restored.preferences.themeMode)
        assertEquals(1, restored.routineDays.size)
        assertEquals("Push", restored.routineDays.first().name)
        assertEquals("Agarre ancho", restored.exercises.first().notes)
        assertEquals(75.0, restored.workoutSets.first().weightKg, 0.01)
        assertEquals(original, restored)
        KovaBackupCodec.validateForRestore(restored)
        val active = restored.workoutSessions.single().copy(finishedAtEpochMillis = null)
        val draft = restored.workoutSets.single().copy(isCompleted = false, completedAtEpochMillis = null)
        val ongoing = restored.copy(workoutSessions = listOf(active), workoutSets = listOf(draft))
        assertEquals(ongoing, KovaBackupCodec.decode(KovaBackupCodec.encode(ongoing)).getOrThrow())
        listOf(
            ongoing.copy(workoutSets = listOf(draft, draft)),
            ongoing.copy(workoutSessions = emptyList()),
            ongoing.copy(exercises = emptyList()),
            ongoing.copy(routineDays = emptyList()),
            ongoing.copy(workoutSessions = listOf(active.copy(dateEpochDay = Long.MAX_VALUE)))
        ).forEach { invalid ->
            assertTrue(runCatching { KovaBackupCodec.validateForRestore(invalid) }.isFailure)
        }
    }

    @Test
    fun `backup codec rejects unsupported schema version`() {
        val bad = """{"schemaVersion": 99}"""
        assertTrue(KovaBackupCodec.decode(bad).isFailure)
    }

    @Test
    fun `backup codec sanitizes non-finite or negative weights cleanly`() {
        val json = """
            {
              "schemaVersion": 1,
              "preferences": {"weeklyGoalDays": 4},
              "routineDays": [],
              "exercises": [],
              "workoutSessions": [],
              "workoutSets": [
                {"id": 1, "sessionId": 1, "exerciseNameSnapshot": "Test", "setIndex": 0, "weightKg": -50.0, "reps": -5}
              ]
            }
        """.trimIndent()
        val restored = KovaBackupCodec.decode(json).getOrThrow()
        assertEquals(0.0, restored.workoutSets.first().weightKg, 0.001)
        assertEquals(0, restored.workoutSets.first().reps)
        assertEquals(1, restored.workoutSets.first().setIndex)
    }

    @Test
    fun `backup codec round-trips ROSE accent palette and 180s exercise rest`() {
        val original = KovaBackupSnapshot(
            exportedAtEpochMillis = 1795460000000L,
            preferences = UserPreferences(
                hasCompletedOnboarding = true,
                accentPalette = AccentPalette.ROSE,
                defaultRestSeconds = 90
            ),
            routineDays = listOf(RoutineDay(id = 1, name = "Push", targetExerciseCount = 4)),
            exercises = listOf(
                Exercise(
                    id = 1,
                    routineDayId = 1,
                    name = "Press militar",
                    isMandatory = true,
                    defaultRestSeconds = 180,
                    manualOneRmKg = 60.0,
                    manualOneRmDateEpochDay = 20780L
                )
            ),
            workoutSessions = emptyList(),
            workoutSets = emptyList()
        )
        val restored = KovaBackupCodec.decode(KovaBackupCodec.encode(original)).getOrThrow()
        assertEquals(AccentPalette.ROSE, restored.preferences.accentPalette)
        assertEquals(180, restored.exercises.first().defaultRestSeconds)
        assertEquals(60.0, restored.exercises.first().manualOneRmKg!!, 0.001)
        assertEquals(20780L, restored.exercises.first().manualOneRmDateEpochDay)
    }

    @Test
    fun `suggestNextRoutine ignores extra occasional days and preserves Push-Pull-Leg cycle`() {
        val push = RoutineDay(id = 1, name = "Push", sortOrder = 0, includeInRotation = true)
        val pull = RoutineDay(id = 2, name = "Pull", sortOrder = 1, includeInRotation = true)
        val leg = RoutineDay(id = 3, name = "Leg", sortOrder = 2, includeInRotation = true)
        val arms = RoutineDay(id = 4, name = "Brazo", sortOrder = 3, includeInRotation = false)
        val all = listOf(push, pull, leg, arms)

        // Fresh start suggests first rotation day (Push)
        assertEquals(push, RoutineSuggester.suggestNextRoutine(all, emptyList()))

        // Doing ONLY an extra day still suggests first rotation day (Push)
        val onlyArms = listOf(
            WorkoutSession(
                id = 1, routineDayId = 4, routineDayNameSnapshot = "Brazo",
                routineColorHexSnapshot = "#A78BFA",
                dateEpochDay = LocalDate.of(2026, 11, 20).toEpochDay(),
                startedAtEpochMillis = 1000L, finishedAtEpochMillis = 2000L,
                targetExerciseCountSnapshot = 4, mandatoryCountSnapshot = 2
            )
        )
        assertEquals(push, RoutineSuggester.suggestNextRoutine(all, onlyArms))

        // Doing Push on Mon, then extra Brazo on Tue -> next rotation day must still be Pull!
        val pushThenArms = listOf(
            WorkoutSession(
                id = 2, routineDayId = 1, routineDayNameSnapshot = "Push",
                routineColorHexSnapshot = "#C6F635",
                dateEpochDay = LocalDate.of(2026, 11, 21).toEpochDay(),
                startedAtEpochMillis = 1000L, finishedAtEpochMillis = 2000L,
                targetExerciseCountSnapshot = 5, mandatoryCountSnapshot = 4
            ),
            WorkoutSession(
                id = 3, routineDayId = 4, routineDayNameSnapshot = "Brazo",
                routineColorHexSnapshot = "#A78BFA",
                dateEpochDay = LocalDate.of(2026, 11, 22).toEpochDay(),
                startedAtEpochMillis = 3000L, finishedAtEpochMillis = 4000L,
                targetExerciseCountSnapshot = 4, mandatoryCountSnapshot = 2
            )
        )
        assertEquals(pull, RoutineSuggester.suggestNextRoutine(all, pushThenArms))

        // After Leg -> wraps straight back to Push (skips Brazo!)
        val afterLeg = pushThenArms + WorkoutSession(
            id = 4, routineDayId = 3, routineDayNameSnapshot = "Leg",
            routineColorHexSnapshot = "#FF6B4A",
            dateEpochDay = LocalDate.of(2026, 11, 24).toEpochDay(),
            startedAtEpochMillis = 5000L, finishedAtEpochMillis = 6000L,
            targetExerciseCountSnapshot = 4, mandatoryCountSnapshot = 3
        )
        assertEquals(push, RoutineSuggester.suggestNextRoutine(all, afterLeg))

        // Fallback when all days are marked extra
        val onlyExtras = listOf(arms)
        assertEquals(arms, RoutineSuggester.suggestNextRoutine(onlyExtras, emptyList()))
    }

    @Test
    fun `exercise link resolver unifies linked ids including archived history and avoids same-routine conflicts`() {
        val pull = RoutineDay(id = 1, name = "Pull", sortOrder = 0)
        val arms = RoutineDay(id = 2, name = "Brazo", sortOrder = 1)
        val push = RoutineDay(id = 3, name = "Push", sortOrder = 2)
        val routinesById = mapOf(1L to pull, 2L to arms, 3L to push)

        val curlPull = Exercise(id = 10, routineDayId = 1, name = "Curl bíceps", linkedGroupId = "grp-curl")
        val curlArms = Exercise(id = 20, routineDayId = 2, name = "Curl bíceps", linkedGroupId = "grp-curl")
        val curlOldArchived = Exercise(id = 30, routineDayId = 3, name = "Curl viejo", linkedGroupId = "grp-curl", isArchived = true)
        val hammerPull = Exercise(id = 11, routineDayId = 1, name = "Martillo")
        val tricepsPush = Exercise(id = 31, routineDayId = 3, name = "Extensión tríceps")

        val allExercises = listOf(curlPull, curlArms, curlOldArchived, hammerPull, tricepsPush)
        val activeExercises = allExercises.filterNot { it.isArchived }

        // Equivalent IDs include archived member so history stays intact
        assertEquals(setOf(10L, 20L, 30L), ExerciseLinkResolver.equivalentExerciseIds(10L, allExercises))
        assertEquals(setOf(10L, 20L, 30L), ExerciseLinkResolver.equivalentExerciseIds(20L, allExercises))
        assertEquals(setOf(11L), ExerciseLinkResolver.equivalentExerciseIds(11L, allExercises))

        // Linked active peers exclude self and archived
        assertEquals(listOf(curlArms), ExerciseLinkResolver.linkedActivePeers(curlPull, activeExercises))

        // When linking curlPull (already linked to Pull & Arms), only Push's tricepsPush is eligible
        // (hammerPull is in Pull -> same routine conflict!)
        val forCurlPull = ExerciseLinkResolver.linkableOptionsForExisting(curlPull, activeExercises, routinesById)
        assertEquals(listOf(31L), forCurlPull.map { it.representativeExercise.id })

        // When creating a NEW exercise in Push, the Pull+Arms curl group appears ONCE (deduplicated)
        val forNewInPush = ExerciseLinkResolver.linkableOptionsForNew(3L, activeExercises, routinesById)
        assertEquals(2, forNewInPush.size) // grp-curl (deduped) + hammerPull
        val curlOpt = forNewInPush.first { it.representativeExercise.linkedGroupId == "grp-curl" }
        assertEquals(listOf("Pull", "Brazo"), curlOpt.routines.map { it.name })
    }

    @Test
    fun `backup codec round-trips includeInRotation and linkedGroupId and decodes v1 legacy backups`() {
        val original = KovaBackupSnapshot(
            exportedAtEpochMillis = 1795460000000L,
            preferences = UserPreferences(hasCompletedOnboarding = true),
            routineDays = listOf(
                RoutineDay(id = 1, name = "Push", sortOrder = 0, includeInRotation = true),
                RoutineDay(id = 2, name = "Brazo", sortOrder = 1, includeInRotation = false)
            ),
            exercises = listOf(
                Exercise(id = 10, routineDayId = 1, name = "Fondos", linkedGroupId = "grp-dips"),
                Exercise(id = 20, routineDayId = 2, name = "Fondos", linkedGroupId = "grp-dips")
            ),
            workoutSessions = emptyList(),
            workoutSets = emptyList()
        )
        val restored = KovaBackupCodec.decode(KovaBackupCodec.encode(original)).getOrThrow()
        assertEquals(true, restored.routineDays[0].includeInRotation)
        assertEquals(false, restored.routineDays[1].includeInRotation)
        assertEquals("grp-dips", restored.exercises[0].linkedGroupId)
        assertEquals("grp-dips", restored.exercises[1].linkedGroupId)

        // Legacy v1 JSON without includeInRotation or linkedGroupId still decodes safely
        val legacyV1 = """
            {
              "schemaVersion": 1,
              "preferences": {"weeklyGoalDays": 3},
              "routineDays": [{"id": 1, "name": "Push", "targetExerciseCount": 5}],
              "exercises": [{"id": 10, "routineDayId": 1, "name": "Press banca"}],
              "workoutSessions": [],
              "workoutSets": []
            }
        """.trimIndent()
        val decodedLegacy = KovaBackupCodec.decode(legacyV1).getOrThrow()
        assertEquals(true, decodedLegacy.routineDays.first().includeInRotation)
        assertEquals(null, decodedLegacy.exercises.first().linkedGroupId)
    }
}
