package com.kova.app.ui.screens

import com.kova.app.tr
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.IconButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kova.app.domain.logic.DayGoalEvaluator
import com.kova.app.domain.logic.WeightFormatter
import com.kova.app.domain.model.BodyWeight
import com.kova.app.domain.model.WeekStatus
import com.kova.app.domain.model.WorkoutSession
import com.kova.app.ui.components.BodyWeightCard
import com.kova.app.ui.components.KovaCard
import com.kova.app.ui.components.GuideButton
import com.kova.app.ui.components.KovaPrimaryButton
import com.kova.app.ui.components.KovaSectionHeader
import com.kova.app.ui.components.KovaStatusPill
import com.kova.app.ui.components.ProgressRing
import com.kova.app.ui.components.parseHexColor
import com.kova.app.ui.state.KovaUiState
import com.kova.app.ui.theme.KovaTheme
import com.kova.app.ui.theme.tabular
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.kova.app.appLocale

private val todayHeaderFormatter get() = DateTimeFormatter.ofPattern(tr("EEEE · MMM d", "EEEE · d MMM"), appLocale)
private val shortHistoryDateFormatter get() = DateTimeFormatter.ofPattern(tr("MMM d", "d MMM"), appLocale)

@Composable
fun TodayScreen(
    uiState: KovaUiState,
    onStartWorkout: (routineDayId: Long) -> Unit,
    onResumeActiveWorkout: () -> Unit,
    onOpenRoutines: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenRoutineDetail: (Long) -> Unit,
    onSaveBodyWeight: (BodyWeight) -> Unit,
    onDeleteBodyWeight: (BodyWeight) -> Unit
) {
    val colors = KovaTheme.colors
    val today = LocalDate.now()
    val accentHighlight = Color(uiState.preferences.accentPalette.previewHexDark)
    var selection by rememberSaveable(uiState.suggestedRoutine?.id, uiState.activeSession?.session?.id) {
        mutableStateOf<Long?>(null)
    }
    val finishedSessions = remember(uiState.allSessions) {
        uiState.allSessions.asSequence().filter { !it.isActive }.take(4).toList()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 14.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Editorial Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = today.format(todayHeaderFormatter).uppercase(appLocale),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = tr("Today", "Hoy"),
                        style = MaterialTheme.typography.displayLarge,
                        color = colors.inkPrimary
                    )
                }
                GuideButton()
            }
        }

        // Active Workout Live Banner
        uiState.activeSession?.let { active ->
            item {
                val routineExercises = uiState.routines
                    .firstOrNull { it.routine.id == active.session.routineDayId }
                    ?.activeExercises.orEmpty()
                val progress = DayGoalEvaluator.evaluate(
                    routineExercises = routineExercises,
                    targetExerciseCount = active.session.targetExerciseCountSnapshot,
                    sessionSets = active.sets
                )
                ActiveSessionBanner(
                    routineName = active.session.routineDayNameSnapshot,
                    routineColorHex = active.session.routineColorHexSnapshot,
                    accentHighlight = accentHighlight,
                    startedAtMillis = active.session.startedAtEpochMillis,
                    completedCount = progress.totalCompleted,
                    targetCount = progress.targetCount,
                    onResume = onResumeActiveWorkout
                )
            }
        }

        if (uiState.activeSession == null) item {
            val suggested = uiState.routines.firstOrNull { it.routine.id == selection }?.routine
                ?: uiState.suggestedRoutine
            val suggestedWrapper = uiState.routines.firstOrNull { it.routine.id == suggested?.id }
            if (suggested != null && suggestedWrapper != null) {
                val exercises = suggestedWrapper.activeExercises
                val mandatory = suggestedWrapper.mandatoryCount
                val target = maxOf(suggested.targetExerciseCount, mandatory)
                val tint = parseHexColor(suggested.colorHex)
                val previous = remember(suggested.id, uiState.allSessions) {
                    uiState.allSessions.firstOrNull { !it.isActive && it.routineDayId == suggested.id }
                }
                var expanded by rememberSaveable(suggested.id) { mutableStateOf(false) }
                KovaCard(
                    contentPadding = PaddingValues(0.dp),
                    borderColor = colors.accentText.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.fillMaxWidth().routineContours(colors.accentText).padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                KovaStatusPill(
                                    text = when {
                                        !suggested.includeInRotation -> tr("Extra day", "Día extra")
                                        suggested.id == uiState.suggestedRoutine?.id -> tr("Next in rotation", "Siguiente en rotación")
                                        else -> tr("Your choice", "Tu elección")
                                    },
                                    containerColor = colors.accentSoft,
                                    contentColor = colors.accentText,
                                    leadingDotColor = tint
                                )
                            }
                            IconButton(onClick = { onOpenRoutineDetail(suggested.id) }) {
                                Icon(Icons.Rounded.Tune, tr("Edit routine", "Configurar rutina"), tint = colors.inkPrimary)
                            }
                        }
                        Text(suggested.name, style = MaterialTheme.typography.displaySmall, color = colors.inkPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            when {
                                exercises.isEmpty() -> tr("Add exercises to get started", "Añade ejercicios para empezar")
                                exercises.size < target -> tr("Goal of $target exercises · ${exercises.size} available", "Objetivo de $target ejercicios · ${exercises.size} disponibles")
                                else -> tr("Goal of $target exercises · $mandatory required", "Meta de $target ejercicios · $mandatory obligatorios")
                            },
                            color = colors.inkSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (previous != null) {
                            val duration = ((previous.finishedAtEpochMillis ?: previous.startedAtEpochMillis) -
                                previous.startedAtEpochMillis) / 60_000
                            Text(
                                tr("Last time", "Última vez") + " · ${previous.date.format(shortHistoryDateFormatter)}" +
                                    if (duration > 0) " · $duration min" else "",
                                color = colors.inkSecondary,
                                style = MaterialTheme.typography.bodySmall.tabular()
                            )
                        }
                        if (exercises.isNotEmpty()) {
                            Text(
                                if (expanded) tr("Hide exercises  −", "Ocultar ejercicios  −") else tr("Show exercises  +", "Ver ejercicios  +"),
                                color = colors.accentText,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.clickable { expanded = !expanded }.padding(vertical = 14.dp)
                            )
                            if (expanded) {
                                exercises.forEachIndexed { index, exercise ->
                                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                                        Text((index + 1).toString().padStart(2, '0'), color = colors.accentText,
                                            style = MaterialTheme.typography.labelMedium.tabular(), modifier = Modifier.width(30.dp))
                                        Text(exercise.name, color = colors.inkPrimary, modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyMedium)
                                        if (!exercise.isMandatory) Text(tr("Optional", "Opcional"), color = colors.inkSecondary,
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        KovaPrimaryButton(
                            text = if (exercises.isEmpty()) tr("Add exercises", "Añadir ejercicios") else tr("Start workout", "Empezar sesión"),
                            icon = if (exercises.isEmpty()) Icons.Rounded.Add else Icons.Rounded.PlayArrow,
                            onClick = {
                                if (exercises.isEmpty()) onOpenRoutineDetail(suggested.id)
                                else onStartWorkout(suggested.id)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (uiState.routines.size > 1) {
                    Row(
                        Modifier.padding(top = 10.dp).fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Switch to", "Cambiar a"), style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
                        uiState.routines.forEach { other ->
                            val routine = other.routine
                            if (routine.id != suggested.id) TodayRoutineQuickChip(
                                name = routine.name + if (routine.includeInRotation) "" else " · extra",
                                colorHex = routine.colorHex,
                                isExtra = !routine.includeInRotation,
                                onClick = { selection = routine.id }
                            )
                        }
                    }
                }
            } else {
                KovaCard(
                    contentPadding = PaddingValues(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = tr("Create your first routine", "Crea tu primera rutina"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.inkPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = tr("Add days like Push, Pull or Legs and choose which exercises are required or optional.", "Añade días como Push, Pull o Leg y define tus ejercicios obligatorios y opcionales."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                    Spacer(Modifier.height(16.dp))
                    KovaPrimaryButton(
                        text = tr("Go to Routines", "Ir a Rutinas"),
                        icon = Icons.Rounded.Add,
                        onClick = onOpenRoutines,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Weekly Ring + Streak Card
        uiState.currentWeekSummary?.let { week ->
            item {
                val met = week.status == WeekStatus.MET
                val ringColor = when {
                    met -> colors.success
                    week.isMathematicallyMissed -> colors.warning
                    else -> if (colors.isDark) colors.accent else colors.accentText
                }
                val progress = (week.daysTrained.toFloat() / week.weeklyGoal.toFloat()).coerceIn(0f, 1f)
                val dayLabels = tr("MTWTFSS", "LMXJVSD").map { it.toString() }

                KovaCard(
                    contentPadding = PaddingValues(20.dp),
                    onClick = onOpenCalendar,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        ProgressRing(
                            progress = progress,
                            ringColor = ringColor,
                            trackColor = colors.surfaceTonal,
                            size = 82.dp,
                            strokeWidth = 8.dp
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${week.daysTrained}/${week.weeklyGoal}",
                                    style = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.Bold),
                                    color = colors.inkPrimary
                                )
                                Text(
                                    text = tr("days", "días"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkTertiary
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("THIS WEEK", "ESTA SEMANA"),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                            Text(
                                text = when {
                                    met -> tr("Goal reached", "Meta cumplida")
                                    week.isMathematicallyMissed -> tr("Keep going", "Sigue sumando")
                                    else -> {
                                        val left = (week.weeklyGoal - week.daysTrained).coerceAtLeast(1)
                                        if (left == 1) tr("1 day left", "Te falta 1 día")
                                        else tr("$left days left", "Te faltan $left días")
                                    }
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = if (met) colors.success else colors.inkPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = if (uiState.weeklyStreak > 0) colors.warning else colors.inkTertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = tr("${uiState.weeklyStreak} wk streak", "${uiState.weeklyStreak} sem. racha"),
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = colors.inkSecondary
                                    )
                                }
                                Text(
                                    text = tr("· ${uiState.thisMonthWorkoutCount} this month", "· ${uiState.thisMonthWorkoutCount} este mes"),
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = colors.inkTertiary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // 7-day miniature week bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                    ) {
                        week.days.forEachIndexed { idx, cell ->
                            val trained = cell.hasWorkout
                            val bg = when {
                                trained -> colors.accent
                                cell.isToday -> colors.accentSoft
                                else -> colors.surfaceTonal
                            }
                            val textCol = when {
                                trained -> colors.onAccent
                                cell.isToday -> colors.accentText
                                else -> colors.inkSecondary
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .widthIn(max = 36.dp)
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .then(
                                        if (cell.isToday && !trained) Modifier.border(
                                            1.5.dp,
                                            colors.accentText,
                                            CircleShape
                                        ) else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (trained) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = dayLabels[idx],
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text(
                                        text = dayLabels[idx],
                                        style = MaterialTheme.typography.labelMedium,
                                        color = textCol
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            BodyWeightCard(
                entries = uiState.bodyWeights,
                unit = uiState.preferences.weightUnit,
                onSave = onSaveBodyWeight,
                onDelete = onDeleteBodyWeight
            )
        }

        // Recent Workouts Section
        if (finishedSessions.isNotEmpty()) {
            item {
                KovaSectionHeader(
                    title = tr("Recent sessions", "Últimas sesiones"),
                    trailing = {
                        Text(
                            text = tr("View calendar", "Ver calendario"),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentText,
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .clickable(onClick = onOpenCalendar)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                )
            }
            item {
                KovaCard(contentPadding = PaddingValues(vertical = 6.dp)) {
                    finishedSessions.forEachIndexed { idx, session ->
                        RecentSessionRow(
                            session = session,
                            onClick = onOpenCalendar
                        )
                        if (idx < finishedSessions.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(1.dp)
                                    .background(colors.borderSubtle)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveSessionBanner(
    routineName: String,
    routineColorHex: String,
    accentHighlight: Color,
    startedAtMillis: Long,
    completedCount: Int,
    targetCount: Int,
    onResume: () -> Unit
) {
    val colors = KovaTheme.colors
    var elapsedSec by remember(startedAtMillis) {
        mutableLongStateOf(((System.currentTimeMillis() - startedAtMillis) / 1000L).coerceAtLeast(0L))
    }
    LaunchedEffect(startedAtMillis) {
        while (true) {
            elapsedSec = ((System.currentTimeMillis() - startedAtMillis) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.islandBg,
        border = BorderStroke(1.dp, Color(0xFF2B303C)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onResume)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(parseHexColor(routineColorHex).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = parseHexColor(routineColorHex),
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column {
                    Text(
                        text = tr("$routineName in progress", "$routineName en curso"),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.islandInk
                    )
                    Text(
                        text = "$completedCount/$targetCount " + tr("exercises", "ejercicios") + " · ${WeightFormatter.formatDuration(elapsedSec)}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.islandInkMuted
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = accentHighlight
            ) {
                Text(
                    text = tr("Resume", "Seguir"),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF0E1203),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun RecentSessionRow(
    session: WorkoutSession,
    onClick: () -> Unit
) {
    val colors = KovaTheme.colors
    val durationSec = ((session.finishedAtEpochMillis ?: session.startedAtEpochMillis) - session.startedAtEpochMillis) / 1000L
    val mins = (durationSec / 60L).coerceAtLeast(1L)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(session.routineColorHexSnapshot))
            )
            Column {
                Text(
                    text = session.routineDayNameSnapshot,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.inkPrimary
                )
                Text(
                    text = "${session.date.format(shortHistoryDateFormatter)} · ${mins} min",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = colors.inkSecondary
                )
            }
        }

        KovaStatusPill(
            text = "${session.completedExerciseCount}/${session.targetExerciseCountSnapshot}" + if (session.isDayGoalMet) " ✓" else "",
            containerColor = if (session.isDayGoalMet) colors.successSoft else colors.surfaceTonal,
            contentColor = if (session.isDayGoalMet) colors.success else colors.inkSecondary
        )
    }
}

@Composable
private fun TodayRoutineQuickChip(
    name: String,
    colorHex: String,
    isExtra: Boolean,
    onClick: () -> Unit
) {
    val colors = KovaTheme.colors
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = if (isExtra) colors.surface else colors.surfaceTonal,
        border = BorderStroke(
            width = 1.dp,
            color = if (isExtra) parseHexColor(colorHex).copy(alpha = 0.55f) else colors.border
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(colorHex))
            )
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkPrimary
            )
        }
    }
}

// Cache the contour lines at their rendered size. Only the upper right corner carries detail.
private fun Modifier.routineContours(tint: Color) = drawWithCache {
    val w = size.width
    val h = minOf(size.height, 220.dp.toPx())
    val wash = Brush.radialGradient(
        listOf(tint.copy(alpha = 0.16f), Color.Transparent),
        center = androidx.compose.ui.geometry.Offset(w, 0f),
        radius = w * 0.82f
    )
    val lines = Path().apply {
        repeat(13) { i ->
            val t = i / 12f
            moveTo(w * (0.50f + 0.32f * t), 0f)
            cubicTo(w * 0.88f, h * 0.20f, w * (0.44f + t * 0.48f), h * 0.55f, w, h * (0.75f - 0.48f * t))
        }
    }
    val stroke = Stroke(width = 1.dp.toPx())
    onDrawBehind {
        drawRect(wash)
        drawPath(lines, tint.copy(alpha = 0.11f), style = stroke)
    }
}
