package com.kova.app.ui.components

import com.kova.app.tr
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kova.app.domain.logic.LinkableExerciseOption
import com.kova.app.domain.model.Exercise
import com.kova.app.domain.model.RoutineColorPresets
import com.kova.app.domain.model.RoutineDay
import com.kova.app.ui.theme.KovaTheme
import com.kova.app.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineDayEditorSheet(
    existing: RoutineDay?,
    minTargetCount: Int = 1,
    onDismiss: () -> Unit,
    onSave: (name: String, colorHex: String, targetCount: Int, includeInRotation: Boolean) -> Unit
) {
    val colors = KovaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var colorHex by remember(existing) { mutableStateOf(existing?.colorHex ?: RoutineColorPresets.hexPalette.first()) }
    var targetCount by remember(existing, minTargetCount) {
        mutableIntStateOf((existing?.targetExerciseCount ?: 5).coerceAtLeast(minTargetCount.coerceAtLeast(1)))
    }
    var includeInRotation by remember(existing) {
        mutableStateOf(existing?.includeInRotation ?: true)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = if (existing == null) tr("New day", "Nuevo día") else tr("Edit day", "Editar día"),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.inkPrimary
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(tr("Name", "Nombre")) },
                placeholder = { Text(tr("E.g. Push, Pull, Legs, Arms…", "Ej. Push, Pull, Leg, Brazos...")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.border,
                    focusedLabelColor = colors.accentText
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Exercise goal", "Objetivo de ejercicios"),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                KovaStepper(
                    value = targetCount,
                    minValue = minTargetCount.coerceAtLeast(1),
                    maxValue = 20,
                    onValueChange = { targetCount = it }
                )
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = tr("Regular rotation (Next day)", "Orden habitual (Siguiente día)"),
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary
            )
            Spacer(Modifier.height(8.dp))
            KovaSegmentedControl(
                options = listOf(true, false),
                selectedOption = includeInRotation,
                labelProvider = { if (it) tr("In rotation", "En rotación") else tr("Extra day", "Día extra") },
                onSelect = { includeInRotation = it }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (includeInRotation) {
                    tr("Part of the regular cycle suggested in Today (e.g. Push → Pull → Legs).", "Forma parte de tu ciclo habitual sugerido en Hoy (p. ej. Push → Pull → Leg).")
                } else {
                    tr("Pick this day anytime (e.g. Arms only) without changing your regular cycle.", "Día ocasional (p. ej. solo brazo): no altera tu ciclo habitual, pero podrás elegirlo cuando quieras.")
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )

            Spacer(Modifier.height(18.dp))

            Text(
                text = "Color",
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RoutineColorPresets.hexPalette.forEach { hex ->
                    val dotColor = parseHexColor(hex)
                    val selected = hex.equals(colorHex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                            .then(
                                if (selected) Modifier.border(2.5.dp, colors.inkPrimary, CircleShape)
                                else Modifier
                            )
                            .clickable { colorHex = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color(0xFF111318),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            KovaPrimaryButton(
                text = if (existing == null) tr("Create day", "Crear día") else tr("Save", "Guardar"),
                enabled = name.trim().isNotEmpty(),
                onClick = { onSave(name.trim(), colorHex, targetCount, includeInRotation) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExerciseEditorSheet(
    existing: Exercise?,
    defaultRestSeconds: Int,
    linkCandidates: List<LinkableExerciseOption> = emptyList(),
    linkedPeers: List<Pair<Exercise, RoutineDay>> = emptyList(),
    onLinkExistingWith: ((targetExerciseId: Long) -> Unit)? = null,
    onUnlinkExisting: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        isMandatory: Boolean,
        restSeconds: Int?,
        linkWithExerciseId: Long?
    ) -> Unit
) {
    val colors = KovaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val restPresets = remember { listOf(60, 90, 120, 150, 180) }

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var isMandatory by remember(existing) { mutableStateOf(existing?.isMandatory ?: true) }
    var restSeconds by remember(existing, defaultRestSeconds) {
        mutableIntStateOf(existing?.defaultRestSeconds ?: defaultRestSeconds)
    }
    var hasCustomRest by remember(existing) {
        mutableStateOf(existing?.defaultRestSeconds != null)
    }
    var selectedLinkOption by remember(existing) { mutableStateOf<LinkableExerciseOption?>(null) }
    var showAllLinkable by remember(existing) { mutableStateOf(false) }

    val matchingSuggestions = remember(name, linkCandidates, selectedLinkOption) {
        if (existing != null || selectedLinkOption != null) return@remember emptyList()
        val q = name.trim()
        if (q.length < 2) return@remember emptyList()
        linkCandidates.filter { opt ->
            opt.memberExercises.any { it.name.contains(q, ignoreCase = true) }
        }.take(3)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = if (existing == null) tr("New exercise", "Nuevo ejercicio") else tr("Edit exercise", "Editar ejercicio"),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.inkPrimary
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(tr("Name", "Nombre")) },
                placeholder = { Text(tr("E.g. Bench press", "Ej. Press banca")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.border,
                    focusedLabelColor = colors.accentText
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Instant match suggestions when typing an exercise that already exists in another routine
            if (matchingSuggestions.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Same exercise on another day? Tap to link charts.", "¿Es el mismo que en otro día? Toca para unir gráfica:"),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accentText
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        matchingSuggestions.forEach { opt ->
                            val routineSummary = opt.routines.joinToString(" · ") { it.name }
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = colors.accentSoft,
                                border = BorderStroke(1.dp, colors.accentText.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .clickable {
                                        selectedLinkOption = opt
                                        name = opt.representativeExercise.name
                                        opt.representativeExercise.defaultRestSeconds?.let {
                                            restSeconds = it
                                            hasCustomRest = true
                                        }
                                        showAllLinkable = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = colors.accentText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${opt.representativeExercise.name} ($routineSummary)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accentText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Link picker for NEW exercise
            if (existing == null && linkCandidates.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                val chosen = selectedLinkOption
                if (chosen != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.accentSoft,
                        border = BorderStroke(1.dp, colors.accentText.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = colors.accentText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = tr("Linked to ${chosen.representativeExercise.name}", "Unido con ${chosen.representativeExercise.name}"),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tr("Shares chart and weights with ", "Comparte gráfica y pesos con ") + chosen.routines.joinToString(" · ") { it.name },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(colors.surface)
                                    .clickable { selectedLinkOption = null },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = tr("Unlink", "Quitar unión"),
                                    tint = colors.inkSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceTonal,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showAllLinkable = !showAllLinkable }
                                    .padding(horizontal = 13.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = colors.accentText,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = tr("Use an exercise from another routine (shared chart)", "Usar ejercicio de otra rutina (misma gráfica)"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.inkPrimary
                                    )
                                }
                                Icon(
                                    imageVector = if (showAllLinkable) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = colors.inkTertiary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            if (showAllLinkable) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 200.dp)
                                        .verticalScroll(rememberScrollState())
                                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    linkCandidates.forEach { opt ->
                                        LinkableOptionRow(
                                            option = opt,
                                            actionLabel = tr("Use", "Usar"),
                                            onClick = {
                                                selectedLinkOption = opt
                                                if (name.isBlank()) {
                                                    name = opt.representativeExercise.name
                                                }
                                                opt.representativeExercise.defaultRestSeconds?.let {
                                                    restSeconds = it
                                                    hasCustomRest = true
                                                }
                                                showAllLinkable = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            KovaSegmentedControl(
                options = listOf(true, false),
                selectedOption = isMandatory,
                labelProvider = { if (it) tr("Required", "Obligatorio") else tr("Optional", "Opcional") },
                onSelect = { isMandatory = it }
            )

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Rest", "Descanso"),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                Text(
                    text = "${restSeconds}s",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = colors.accentText
                )
            }
            Spacer(Modifier.height(8.dp))
            KovaSegmentedControl(
                options = restPresets,
                selectedOption = restSeconds.takeIf { it in restPresets },
                labelProvider = { "${it}s" },
                onSelect = {
                    restSeconds = it
                    hasCustomRest = true
                }
            )

            // Link management when editing an EXISTING exercise
            if (existing != null && (linkedPeers.isNotEmpty() || (linkCandidates.isNotEmpty() && onLinkExistingWith != null))) {
                Spacer(Modifier.height(18.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceTonal,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = colors.accentText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (linkedPeers.isNotEmpty()) tr("Linked to other routines", "Unido con otras rutinas") else tr("Link to another routine", "Unir con otra rutina"),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkPrimary
                                )
                            }
                            if (linkedPeers.isNotEmpty() && onUnlinkExisting != null) {
                                Text(
                                    text = tr("Unlink", "Desvincular"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.danger,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .clickable {
                                            onUnlinkExisting()
                                            onDismiss()
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (linkedPeers.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                linkedPeers.forEach { (peer, routine) ->
                                    KovaStatusPill(
                                        text = "${routine.name} · ${peer.name}",
                                        containerColor = colors.surface,
                                        contentColor = colors.inkPrimary,
                                        leadingDotColor = parseHexColor(routine.colorHex)
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = tr("Link the same exercise across days to share its chart and weights.", "Únelo si entrenas este mismo ejercicio en otro día para unificar su gráfica y pesos."),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }

                        if (linkCandidates.isNotEmpty() && onLinkExistingWith != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surface)
                                    .clickable { showAllLinkable = !showAllLinkable }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (linkedPeers.isEmpty()) tr("Choose exercise to link", "Elegir ejercicio para unir") else tr("+ Link another day", "+ Unir con otro día"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentText
                                )
                                Icon(
                                    imageVector = if (showAllLinkable) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = colors.accentText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (showAllLinkable) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 180.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    linkCandidates.forEach { opt ->
                                        LinkableOptionRow(
                                            option = opt,
                                            actionLabel = tr("Link", "Unir"),
                                            onClick = {
                                                onLinkExistingWith(opt.representativeExercise.id)
                                                onDismiss()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            KovaPrimaryButton(
                text = if (existing == null) tr("Add exercise", "Añadir ejercicio") else tr("Save", "Guardar"),
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    onSave(
                        name.trim(),
                        isMandatory,
                        if (hasCustomRest) restSeconds else null,
                        selectedLinkOption?.representativeExercise?.id
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkExercisePickerSheet(
    sourceExerciseName: String,
    options: List<LinkableExerciseOption>,
    onDismiss: () -> Unit,
    onSelect: (targetExerciseId: Long) -> Unit
) {
    val colors = KovaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(options, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) options
        else options.filter { opt ->
            opt.memberExercises.any { it.name.contains(q, ignoreCase = true) } ||
                opt.routines.any { it.name.contains(q, ignoreCase = true) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tr("Link “$sourceExerciseName”", "Unir «$sourceExerciseName»"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.inkPrimary
                )
                Text(
                    text = tr("Both days will share charts, personal records and recent weights. You can unlink them anytime without losing data.", "Se unificarán gráficas, récords (PR) y últimos pesos entre ambos días. Podrás desvincularlo cuando quieras sin perder datos."),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }

            if (options.size > 5) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(tr("Search exercises or days…", "Buscar ejercicio o día...")) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.inkTertiary
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filtered.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceTonal,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (options.isEmpty()) {
                            tr("No exercises available to link from other routines.", "No hay otros ejercicios disponibles en otras rutinas para unir.")
                        } else {
                            tr("No exercises match “$searchQuery”.", "Ningún ejercicio coincide con «$searchQuery».")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filtered.forEach { option ->
                        LinkableOptionRow(
                            option = option,
                            actionLabel = tr("Link", "Unir"),
                            onClick = { onSelect(option.representativeExercise.id) }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TextButton(onClick = onDismiss) {
                    Text(tr("Cancel", "Cancelar"), color = colors.inkSecondary)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkableOptionRow(
    option: LinkableExerciseOption,
    actionLabel: String,
    onClick: () -> Unit
) {
    val colors = KovaTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = option.representativeExercise.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    option.routines.forEach { routine ->
                        KovaStatusPill(
                            text = routine.name,
                            containerColor = colors.surfaceTonal,
                            contentColor = colors.inkSecondary,
                            leadingDotColor = parseHexColor(routine.colorHex)
                        )
                    }
                }
            }
            Spacer(Modifier.size(8.dp))
            KovaStatusPill(
                text = actionLabel,
                containerColor = colors.accentSoft,
                contentColor = colors.accentText
            )
        }
    }
}
