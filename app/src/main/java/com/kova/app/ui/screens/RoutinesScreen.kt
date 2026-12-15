package com.kova.app.ui.screens

import com.kova.app.tr
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.IconButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kova.app.domain.logic.LinkableExerciseOption
import com.kova.app.domain.model.Exercise
import com.kova.app.domain.model.ExerciseAnalytics
import com.kova.app.domain.model.ProgressTrend
import com.kova.app.domain.model.RoutineDay
import com.kova.app.domain.model.RoutineWithExercises
import com.kova.app.ui.components.ExerciseEditorSheet
import com.kova.app.ui.components.KovaCard
import com.kova.app.ui.components.KovaPrimaryButton
import com.kova.app.ui.components.KovaSecondaryButton
import com.kova.app.ui.components.KovaSectionHeader
import com.kova.app.ui.components.KovaStatusPill
import com.kova.app.ui.components.KovaStepper
import com.kova.app.ui.components.RoutineDayEditorSheet
import com.kova.app.ui.components.parseHexColor
import com.kova.app.ui.theme.KovaTheme
import com.kova.app.ui.theme.tabular

@Composable
fun RoutinesScreen(
    routines: List<RoutineWithExercises>,
    hasActiveSession: Boolean,
    onCreateRoutineDay: (name: String, colorHex: String, targetCount: Int, includeInRotation: Boolean) -> Unit,
    onReorderRoutines: (orderedRoutineIds: List<Long>) -> Unit,
    onOpenRoutineDetail: (Long) -> Unit,
    onStartWorkout: (Long) -> Unit
) {
    val colors = KovaTheme.colors
    var showCreateSheet by remember { mutableStateOf(false) }
    var isReordering by remember { mutableStateOf(false) }

    var query by rememberSaveable { mutableStateOf("") }
    val term = query.trim()
    val (rotationRoutines, extraRoutines) = remember(routines, term) {
        routines.filter { day ->
            term.isEmpty() || day.routine.name.contains(term, ignoreCase = true) ||
                day.exercises.any { !it.isArchived && it.name.contains(term, ignoreCase = true) }
        }.partition { it.routine.includeInRotation }
    }

    fun moveRotationRoutine(index: Int, delta: Int) {
        val target = index + delta
        if (target !in rotationRoutines.indices) return
        val mutable = rotationRoutines.map { it.routine.id }.toMutableList()
        val moved = mutable.removeAt(index)
        mutable.add(target, moved)
        onReorderRoutines(mutable + extraRoutines.map { it.routine.id })
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = tr("YOUR PROGRAM", "TU PROGRAMA"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = tr("Routines", "Rutinas"),
                        style = MaterialTheme.typography.displayLarge,
                        color = colors.inkPrimary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = colors.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .clickable { showCreateSheet = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tr("New day", "Nuevo día"),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onAccent
                        )
                    }
                }
            }
        }

        if (routines.isEmpty()) {
            item {
                KovaCard(contentPadding = PaddingValues(24.dp)) {
                    Text(
                        text = tr("No routine days yet", "Sin días de rutina todavía"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.inkPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = tr("Add days like Push, Pull or Legs and set up required and optional exercises.", "Añade días como Push, Pull o Leg y configura tus ejercicios obligatorios y opcionales."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                    Spacer(Modifier.height(18.dp))
                    KovaPrimaryButton(
                        text = tr("Create first day", "Crear primer día"),
                        icon = Icons.Rounded.Add,
                        onClick = { showCreateSheet = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            if (!isReordering) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        placeholder = { Text(tr("Search days or exercises", "Buscar día o ejercicio")) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, tr("Clear search", "Borrar búsqueda"))
                                }
                            }
                        }
                    )
                }
            }
            if (rotationRoutines.isEmpty() && extraRoutines.isEmpty()) {
                item {
                    Text(tr("No matches. Try another name.", "No hay coincidencias. Prueba con otro nombre."), color = colors.inkSecondary)
                }
            }
            if (rotationRoutines.isNotEmpty()) {
                item {
                    KovaSectionHeader(
                        title = tr("Rotation (${rotationRoutines.size})", "Rotación habitual (${rotationRoutines.size})"),
                        trailing = {
                            if (rotationRoutines.size >= 2 && term.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = if (isReordering) colors.accentSoft else colors.surfaceTonal,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .clickable { isReordering = !isReordering }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapVert,
                                            contentDescription = null,
                                            tint = if (isReordering) colors.accentText else colors.inkSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (isReordering) tr("Done", "Listo") else tr("Reorder", "Ordenar"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isReordering) colors.accentText else colors.inkSecondary
                                        )
                                    }
                                }
                            } else if (term.isEmpty()) {
                                Text(
                                    text = tr("Cycle order", "Orden del ciclo"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkTertiary
                                )
                            }
                        }
                    )
                }
                itemsIndexed(rotationRoutines, key = { _, it -> it.routine.id }) { idx, wrapper ->
                    RoutineSummaryCard(
                        wrapper = wrapper,
                        searchTerm = term,
                        rotationOrderNumber = if (rotationRoutines.size > 1 && term.isEmpty()) idx + 1 else null,
                        isReordering = isReordering,
                        canMoveUp = idx > 0,
                        canMoveDown = idx < rotationRoutines.lastIndex,
                        onMoveUp = { moveRotationRoutine(idx, -1) },
                        onMoveDown = { moveRotationRoutine(idx, +1) },
                        canQuickStart = !hasActiveSession,
                        onClick = { onOpenRoutineDetail(wrapper.routine.id) },
                        onStart = { onStartWorkout(wrapper.routine.id) }
                    )
                }
            }

            if (extraRoutines.isNotEmpty()) {
                item {
                    KovaSectionHeader(
                        title = tr("Extra days (${extraRoutines.size})", "Días extras (${extraRoutines.size})"),
                        trailing = {
                            Text(
                                text = tr("Outside the rotation", "Fuera del ciclo habitual"),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkTertiary
                            )
                        }
                    )
                }
                items(extraRoutines, key = { it.routine.id }) { wrapper ->
                    RoutineSummaryCard(
                        wrapper = wrapper,
                        searchTerm = term,
                        rotationOrderNumber = null,
                        isReordering = false,
                        canMoveUp = false,
                        canMoveDown = false,
                        onMoveUp = {},
                        onMoveDown = {},
                        canQuickStart = !hasActiveSession,
                        onClick = { onOpenRoutineDetail(wrapper.routine.id) },
                        onStart = { onStartWorkout(wrapper.routine.id) }
                    )
                }
            }
        }
    }

    if (showCreateSheet) {
        RoutineDayEditorSheet(
            existing = null,
            onDismiss = { showCreateSheet = false },
            onSave = { name, colorHex, target, includeInRotation ->
                onCreateRoutineDay(name, colorHex, target, includeInRotation)
                showCreateSheet = false
            }
        )
    }
}

@Composable
private fun RoutineSummaryCard(
    searchTerm: String,
    wrapper: RoutineWithExercises,
    rotationOrderNumber: Int?,
    isReordering: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    canQuickStart: Boolean,
    onClick: () -> Unit,
    onStart: () -> Unit
) {
    val colors = KovaTheme.colors
    val routine = wrapper.routine
    val active = remember(wrapper) { wrapper.activeExercises }
    val mandatory = active.count { it.isMandatory }
    val optional = active.size - mandatory
    val target = maxOf(routine.targetExerciseCount, mandatory)
    val dotColor = parseHexColor(routine.colorHex)

    KovaCard(
        onClick = if (isReordering) null else onClick,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (rotationOrderNumber != null) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(dotColor.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$rotationOrderNumber",
                            style = MaterialTheme.typography.labelMedium.tabular().copy(fontWeight = FontWeight.Bold),
                            color = dotColor
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Text(
                    text = routine.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isReordering) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (canMoveUp) colors.surfaceTonal else colors.surfaceTonal.copy(alpha = 0.4f))
                            .clickable(enabled = canMoveUp, onClick = onMoveUp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = tr("Move up", "Subir"),
                            tint = if (canMoveUp) colors.inkPrimary else colors.inkTertiary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (canMoveDown) colors.surfaceTonal else colors.surfaceTonal.copy(alpha = 0.4f))
                            .clickable(enabled = canMoveDown, onClick = onMoveDown),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = tr("Move down", "Bajar"),
                            tint = if (canMoveDown) colors.inkPrimary else colors.inkTertiary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canQuickStart) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = colors.accentSoft,
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .clickable(onClick = onStart)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = tr("Start", "Empezar"),
                                    tint = colors.accentText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tr("Train", "Entrenar"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentText
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.inkTertiary
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        val missing = (target - active.size).coerceAtLeast(0)
        Text(
            text = when {
                missing > 0 -> tr("Goal: $target · Add $missing more", "Objetivo $target · Faltan $missing por añadir")
                target == mandatory -> tr("$mandatory required · $optional optional", "$mandatory obligatorios · $optional opcionales")
                mandatory == 0 -> tr("Choose $target of $optional exercises", "Elige $target de $optional ejercicios")
                else -> tr("$mandatory required + ${target - mandatory} of $optional optional", "$mandatory obligatorios + ${target - mandatory} de $optional opcionales")
            },
            color = if (missing > 0) colors.warning else colors.inkPrimary,
            style = MaterialTheme.typography.labelLarge.tabular()
        )
        Spacer(Modifier.height(8.dp))
        // Required exercises, choices needed and remaining alternatives.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            val slots = maxOf(target, active.size)
            if (slots in 1..24) {
                repeat(slots) { index ->
                    val tint = when {
                        index >= active.size -> colors.warning
                        index < mandatory -> dotColor
                        index < target -> dotColor.copy(alpha = 0.55f)
                        else -> colors.border
                    }
                    Box(Modifier.weight(1f).height(5.dp).background(tint, CircleShape))
                }
            }
        }

        if (active.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            val preview = remember(active, searchTerm) {
                active.filter { it.name.contains(searchTerm, ignoreCase = true) }.ifEmpty { active }
            }
            Text(
                text = preview.take(4).joinToString(" · ") { it.name } +
                    if (preview.size > 4) "  +${preview.size - 4}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Spacer(Modifier.height(10.dp))
            Text(
                text = tr("Tap to add required and optional exercises", "Toca para añadir ejercicios obligatorios y opcionales"),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkTertiary
            )
        }
    }
}

@Composable
fun RoutineDetailScreen(
    wrapper: RoutineWithExercises?,
    defaultRestSeconds: Int,
    hasActiveSession: Boolean,
    isActiveSessionForThisRoutine: Boolean,
    analyticsByExerciseId: Map<Long, ExerciseAnalytics>,
    linkedRoutineNamesByExerciseId: Map<Long, List<String>>,
    linkableOptionsForNew: List<LinkableExerciseOption>,
    linkedPeersProvider: (Exercise) -> List<Pair<Exercise, RoutineDay>>,
    linkableOptionsForExistingProvider: (Exercise) -> List<LinkableExerciseOption>,
    onBack: () -> Unit,
    onStartWorkout: (Long) -> Unit,
    onUpdateRoutine: (RoutineDay) -> Unit,
    onDeleteRoutine: (Long) -> Unit,
    onCreateExercise: (routineDayId: Long, name: String, isMandatory: Boolean, restSeconds: Int?, linkWithExerciseId: Long?) -> Unit,
    onUpdateExercise: (Exercise) -> Unit,
    onLinkExercises: (exerciseId: Long, targetExerciseId: Long) -> Unit,
    onUnlinkExercise: (exerciseId: Long) -> Unit,
    onDeleteExercise: (Long) -> Unit,
    onOpenExerciseDetail: (Long) -> Unit
) {
    val colors = KovaTheme.colors
    if (wrapper == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas),
            contentAlignment = Alignment.Center
        ) {
            KovaSecondaryButton(text = tr("Back", "Volver"), onClick = onBack)
        }
        return
    }

    val routine = wrapper.routine
    val active = remember(wrapper) { wrapper.activeExercises }
    val (mandatoryExercises, optionalExercises) = remember(active) { active.partition { it.isMandatory } }
    val target = maxOf(routine.targetExerciseCount, mandatoryExercises.size.coerceAtLeast(1))
    val optionalRequired = (target - mandatoryExercises.size).coerceAtLeast(0)

    var showEditRoutineSheet by remember { mutableStateOf(false) }
    var showDeleteRoutineConfirm by remember { mutableStateOf(false) }
    var showAddExerciseSheet by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<Exercise?>(null) }
    var deletingExercise by remember { mutableStateOf<Exercise?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Navigation Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .background(colors.surface)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr("Back", "Volver"),
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(routine.colorHex))
                        )
                        Text(
                            text = routine.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.surface)
                            .clickable { showEditRoutineSheet = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = tr("Edit day", "Editar día"),
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (!isActiveSessionForThisRoutine) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.dangerSoft)
                                .clickable { showDeleteRoutineConfirm = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = tr("Delete day", "Eliminar día"),
                                tint = colors.danger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Daily Target Control Card
        item {
            KovaCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showEditRoutineSheet = true },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KovaStatusPill(
                        text = if (routine.includeInRotation) tr("In rotation", "En rotación habitual") else tr("Extra day (outside rotation)", "Día extra (fuera de rotación)"),
                        containerColor = if (routine.includeInRotation) colors.accentSoft else colors.surfaceTonal,
                        contentColor = if (routine.includeInRotation) colors.accentText else colors.inkSecondary
                    )
                    Text(
                        text = tr("Change", "Cambiar"),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkTertiary
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("Exercise goal", "Objetivo de ejercicios"),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary
                        )
                        Spacer(Modifier.height(3.dp))
                        val explanation = when {
                            active.isEmpty() -> tr("Add required or optional exercises", "Añade ejercicios obligatorios u opcionales")
                            active.size < target ->
                                tr("${active.size} available · Add ${target - active.size} more or lower your goal", "Tienes ${active.size} ejercicios · añade ${target - active.size} más o baja el objetivo")
                            optionalRequired == 0 -> tr("Required to finish the day: ${mandatoryExercises.size}", "${mandatoryExercises.size} obligatorios completan el día")
                            else -> tr("${mandatoryExercises.size} required + $optionalRequired of ${optionalExercises.size} optional", "${mandatoryExercises.size} obligatorios + $optionalRequired de ${optionalExercises.size} opcionales")
                        }
                        Text(
                            text = explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                    KovaStepper(
                        value = target,
                        minValue = mandatoryExercises.size.coerceAtLeast(1),
                        maxValue = 20,
                        onValueChange = { next ->
                            onUpdateRoutine(routine.copy(targetExerciseCount = next))
                        }
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!hasActiveSession) {
                        KovaPrimaryButton(
                            text = tr("Start", "Empezar"),
                            icon = Icons.Rounded.PlayArrow,
                            onClick = { onStartWorkout(routine.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    KovaSecondaryButton(
                        text = tr("Add exercise", "Añadir ejercicio"),
                        icon = Icons.Rounded.Add,
                        onClick = { showAddExerciseSheet = true },
                        modifier = if (hasActiveSession) Modifier.fillMaxWidth() else Modifier.weight(1.3f)
                    )
                }
            }
        }

        // Mandatory Exercises Section
        if (mandatoryExercises.isNotEmpty()) {
            item {
                KovaSectionHeader(
                    title = tr("Required (${mandatoryExercises.size})", "Obligatorios (${mandatoryExercises.size})"),
                    trailing = {
                        Text(
                            text = tr("Every session", "Siempre en cada sesión"),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkTertiary
                        )
                    }
                )
            }
            items(mandatoryExercises, key = { it.id }) { ex ->
                RoutineExerciseRowCard(
                    exercise = ex,
                    defaultRestSeconds = defaultRestSeconds,
                    analytics = analyticsByExerciseId[ex.id],
                    linkedRoutineNames = linkedRoutineNamesByExerciseId[ex.id].orEmpty(),
                    onOpenAnalytics = { onOpenExerciseDetail(ex.id) },
                    onEdit = { editingExercise = ex },
                    onDelete = { deletingExercise = ex }
                )
            }
        }

        // Optional Exercises Section
        if (optionalExercises.isNotEmpty()) {
            item {
                KovaSectionHeader(
                    title = tr("Optional (${optionalExercises.size})", "Opcionales (${optionalExercises.size})"),
                    trailing = {
                        Text(
                            text = if (optionalRequired > 0) tr("Choose at least $optionalRequired", "Elige al menos $optionalRequired") else tr("Extras", "Extras"),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkTertiary
                        )
                    }
                )
            }
            items(optionalExercises, key = { it.id }) { ex ->
                RoutineExerciseRowCard(
                    exercise = ex,
                    defaultRestSeconds = defaultRestSeconds,
                    analytics = analyticsByExerciseId[ex.id],
                    linkedRoutineNames = linkedRoutineNamesByExerciseId[ex.id].orEmpty(),
                    onOpenAnalytics = { onOpenExerciseDetail(ex.id) },
                    onEdit = { editingExercise = ex },
                    onDelete = { deletingExercise = ex }
                )
            }
        }

        if (active.isEmpty()) {
            item {
                KovaCard(contentPadding = PaddingValues(22.dp)) {
                    Text(
                        text = tr("No exercises in ${routine.name} yet", "Todavía no hay ejercicios en ${routine.name}"),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tr("Add exercises and mark each as required or optional.", "Añade tus ejercicios y marca cuáles son obligatorios y cuáles son opcionales."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }
            }
        }
    }

    if (showEditRoutineSheet) {
        RoutineDayEditorSheet(
            existing = routine,
            minTargetCount = mandatoryExercises.size.coerceAtLeast(1),
            onDismiss = { showEditRoutineSheet = false },
            onSave = { name, colorHex, newTarget, includeInRotation ->
                onUpdateRoutine(
                    routine.copy(
                        name = name,
                        colorHex = colorHex,
                        targetExerciseCount = newTarget,
                        includeInRotation = includeInRotation
                    )
                )
                showEditRoutineSheet = false
            }
        )
    }

    if (showAddExerciseSheet) {
        ExerciseEditorSheet(
            existing = null,
            defaultRestSeconds = defaultRestSeconds,
            linkCandidates = linkableOptionsForNew,
            onDismiss = { showAddExerciseSheet = false },
            onSave = { name, mandatory, rest, linkWithExerciseId ->
                onCreateExercise(routine.id, name, mandatory, rest, linkWithExerciseId)
                showAddExerciseSheet = false
            }
        )
    }

    editingExercise?.let { ex ->
        val peers = remember(ex, wrapper) { linkedPeersProvider(ex) }
        val candidates = remember(ex, wrapper) { linkableOptionsForExistingProvider(ex) }
        ExerciseEditorSheet(
            existing = ex,
            defaultRestSeconds = defaultRestSeconds,
            linkCandidates = candidates,
            linkedPeers = peers,
            onLinkExistingWith = { targetId -> onLinkExercises(ex.id, targetId) },
            onUnlinkExisting = { onUnlinkExercise(ex.id) },
            onDismiss = { editingExercise = null },
            onSave = { name, mandatory, rest, _ ->
                onUpdateExercise(
                    ex.copy(
                        name = name,
                        isMandatory = mandatory,
                        isBodyweight = false,
                        notes = "",
                        defaultRestSeconds = rest
                    )
                )
                editingExercise = null
            }
        )
    }

    if (showDeleteRoutineConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteRoutineConfirm = false },
            containerColor = colors.surface,
            title = { Text(tr("Delete ${routine.name}?", "¿Eliminar ${routine.name}?"), color = colors.inkPrimary) },
            text = {
                Text(
                    tr("This will remove it from your active routines. Past workouts will stay in your calendar.", "Se quitará de tus rutinas activas, pero tus entrenamientos pasados seguirán intactos en el calendario."),
                    color = colors.inkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteRoutineConfirm = false
                    onDeleteRoutine(routine.id)
                    onBack()
                }) {
                    Text(tr("Delete", "Eliminar"), color = colors.danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteRoutineConfirm = false }) {
                    Text(tr("Cancel", "Cancelar"), color = colors.inkSecondary)
                }
            }
        )
    }

    deletingExercise?.let { ex ->
        AlertDialog(
            onDismissRequest = { deletingExercise = null },
            containerColor = colors.surface,
            title = { Text(tr("Remove ${ex.name}?", "¿Quitar ${ex.name}?"), color = colors.inkPrimary) },
            text = {
                Text(
                    tr("This will hide it from the routine. Past calendar entries will stay intact.", "Se ocultará de esta rutina. Los registros pasados en tu calendario no se borrarán."),
                    color = colors.inkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteExercise(ex.id)
                    deletingExercise = null
                }) {
                    Text(tr("Remove", "Quitar"), color = colors.danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingExercise = null }) {
                    Text(tr("Cancel", "Cancelar"), color = colors.inkSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineExerciseRowCard(
    exercise: Exercise,
    defaultRestSeconds: Int,
    analytics: ExerciseAnalytics?,
    linkedRoutineNames: List<String>,
    onOpenAnalytics: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = KovaTheme.colors
    val restSeconds = exercise.defaultRestSeconds ?: defaultRestSeconds
    KovaCard(
        onClick = onOpenAnalytics,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    KovaStatusPill(
                        text = "${restSeconds}s",
                        containerColor = colors.surfaceTonal,
                        contentColor = colors.inkSecondary
                    )
                    if (linkedRoutineNames.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = colors.accentSoft
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = tr("Linked", "Unido"),
                                    tint = colors.accentText,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = linkedRoutineNames.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (analytics != null && analytics.points.isNotEmpty()) {
                        val (pillBg, pillFg) = when (analytics.trend) {
                            ProgressTrend.NEW_PR -> colors.successSoft to colors.success
                            ProgressTrend.IMPROVING -> colors.accentSoft to colors.accentText
                            ProgressTrend.PLATEAU -> colors.warningSoft to colors.warning
                            ProgressTrend.DIP -> colors.surfaceTonal to colors.inkSecondary
                            ProgressTrend.BUILDING_HISTORY -> colors.surfaceTonal to colors.inkSecondary
                        }
                        KovaStatusPill(
                            text = analytics.trend.badgeLabel,
                            containerColor = pillBg,
                            contentColor = pillFg
                        )
                        Text(
                            text = analytics.points.last().bestSetDescription,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = colors.inkSecondary,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    } else {
                        Text(
                            text = tr("No entries yet", "Sin registros aún"),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkTertiary,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onEdit),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = tr("Edit", "Editar"),
                        tint = colors.inkTertiary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = tr("Delete", "Eliminar"),
                        tint = colors.inkTertiary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = tr("View chart", "Ver gráfica"),
                    tint = colors.inkTertiary
                )
            }
        }
    }
}
