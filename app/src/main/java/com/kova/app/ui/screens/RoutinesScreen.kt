package com.kova.app.ui.screens

import com.kova.app.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.kova.app.domain.model.RoutineDay
import com.kova.app.domain.model.RoutineWithExercises
import com.kova.app.ui.components.ExerciseEditorSheet
import com.kova.app.ui.components.KovaCard
import com.kova.app.ui.components.KovaPrimaryButton
import com.kova.app.ui.components.KovaSecondaryButton
import com.kova.app.ui.components.KovaSectionHeader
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
                        text = tr("Add days like Push, Pull or Legs and fill them with exercises.", "Añade días como Push, Pull o Leg y ponles ejercicios."),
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
                        title = tr("Rotation", "Rotación habitual"),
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
                            }
                        }
                    )
                }
                itemsIndexed(rotationRoutines, key = { _, it -> it.routine.id }) { idx, wrapper ->
                    RoutineSummaryCard(
                        wrapper = wrapper,
                        searchTerm = term,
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
                        title = tr("Extra days", "Días extra")
                    )
                }
                items(extraRoutines, key = { it.routine.id }) { wrapper ->
                    RoutineSummaryCard(
                        wrapper = wrapper,
                        searchTerm = term,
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
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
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

        Spacer(Modifier.height(6.dp))
        val matches = if (searchTerm.isEmpty()) emptyList()
        else active.filter { it.name.contains(searchTerm, ignoreCase = true) }
        Text(
            text = when {
                matches.isNotEmpty() -> matches.joinToString(" · ") { it.name }
                active.isEmpty() -> tr("No exercises yet", "Sin ejercicios todavía")
                active.size == 1 -> tr("1 exercise", "1 ejercicio")
                else -> tr("${active.size} exercises", "${active.size} ejercicios")
            },
            style = MaterialTheme.typography.bodyMedium.tabular(),
            color = colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 22.dp)
        )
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
    // The goal can never be lower than the exercises marked as required.
    val minTarget = wrapper.mandatoryCount.coerceAtLeast(1)
    val target = maxOf(routine.targetExerciseCount, minTarget)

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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("Exercises per session", "Ejercicios por sesión"),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary
                        )
                        if (active.isNotEmpty() && active.size < target) {
                            Text(
                                text = tr("This day only has ${active.size}", "Este día solo tiene ${active.size}"),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.warning
                            )
                        }
                    }
                    KovaStepper(
                        value = target,
                        minValue = minTarget,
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

        items(active, key = { it.id }) { ex ->
            RoutineExerciseRowCard(
                exercise = ex,
                analytics = analyticsByExerciseId[ex.id],
                isLinked = linkedRoutineNamesByExerciseId[ex.id].orEmpty().isNotEmpty(),
                onOpenAnalytics = { onOpenExerciseDetail(ex.id) },
                onEdit = { editingExercise = ex },
                onDelete = { deletingExercise = ex }
            )
        }

        if (active.isEmpty()) {
            item {
                KovaCard(contentPadding = PaddingValues(22.dp)) {
                    Text(
                        text = tr("No exercises in ${routine.name} yet", "Todavía no hay ejercicios en ${routine.name}"),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                }
            }
        }
    }

    if (showEditRoutineSheet) {
        RoutineDayEditorSheet(
            existing = routine,
            minTargetCount = minTarget,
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

@Composable
private fun RoutineExerciseRowCard(
    exercise: Exercise,
    analytics: ExerciseAnalytics?,
    isLinked: Boolean,
    onOpenAnalytics: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = KovaTheme.colors
    KovaCard(
        onClick = onOpenAnalytics,
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLinked) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = tr("Linked", "Unido"),
                            tint = colors.inkTertiary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                analytics?.points?.lastOrNull()?.let { last ->
                    Text(
                        text = last.bestSetDescription,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.inkSecondary
                    )
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Edit, tr("Edit", "Editar"), tint = colors.inkTertiary, modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.DeleteOutline, tr("Delete", "Eliminar"), tint = colors.inkTertiary, modifier = Modifier.size(17.dp))
            }
        }
    }
}
