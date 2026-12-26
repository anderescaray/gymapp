package com.kova.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kova.app.appLocale
import com.kova.app.domain.logic.WeightFormatter
import com.kova.app.domain.model.BodyWeight
import com.kova.app.domain.model.WeightUnit
import com.kova.app.tr
import com.kova.app.ui.theme.KovaTheme
import com.kova.app.ui.theme.tabular
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

private val dayFormatter get() = DateTimeFormatter.ofPattern(tr("MMM d", "d MMM"), appLocale)
private val dayWithYearFormatter get() = DateTimeFormatter.ofPattern(tr("MMM d, yyyy", "d MMM yyyy"), appLocale)

private const val MIN_KG = 20.0
private const val MAX_KG = 400.0

private fun LocalDate.label(today: LocalDate): String = when {
    this == today -> tr("Today", "Hoy")
    year == today.year -> format(dayFormatter)
    else -> format(dayWithYearFormatter)
}

/** One decimal, without the half-pound rounding used for gym plates. */
internal fun bodyWeightDisplay(kg: Double, unit: WeightUnit): Double {
    val value = if (unit == WeightUnit.LB) kg * WeightFormatter.LB_PER_KG else kg
    return (value * 10).roundToInt() / 10.0
}

internal fun formatBodyWeight(kg: Double, unit: WeightUnit) =
    "${WeightFormatter.formatNumber(bodyWeightDisplay(kg, unit))} ${unit.label}"

/** Difference between the two displayed values, so it always matches what is on screen. */
internal fun formatBodyWeightChange(fromKg: Double, toKg: Double, unit: WeightUnit): String {
    val change = bodyWeightDisplay(toKg, unit) - bodyWeightDisplay(fromKg, unit)
    val sign = when {
        change > 0.049 -> "+"
        change < -0.049 -> "−"
        else -> ""
    }
    return "$sign${WeightFormatter.formatNumber(abs(change))} ${unit.label}"
}

/** Weigh-in from about a month before the latest one, or the oldest there is. */
internal fun bodyWeightBaseline(entries: List<BodyWeight>): BodyWeight? {
    val latest = entries.lastOrNull() ?: return null
    return (entries.lastOrNull { it.dateEpochDay <= latest.dateEpochDay - 30 } ?: entries.first())
        .takeIf { it != latest }
}

/** [entries] must be sorted by date, oldest first. */
@Composable
fun BodyWeightCard(
    entries: List<BodyWeight>,
    unit: WeightUnit,
    onSave: (BodyWeight) -> Unit,
    onDelete: (BodyWeight) -> Unit
) {
    val colors = KovaTheme.colors
    val today = LocalDate.now()
    val latest = entries.lastOrNull()
    var showSheet by rememberSaveable { mutableStateOf(false) }

    KovaCard(
        onClick = { showSheet = true },
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    tr("Body weight", "Peso corporal"),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )
                Text(
                    latest?.date?.label(today) ?: tr("Tap to log it", "Toca para apuntarlo"),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
            if (latest != null) Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatBodyWeight(latest.weightKg, unit),
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    color = colors.inkPrimary
                )
                bodyWeightBaseline(entries)?.let { base ->
                    val change = formatBodyWeightChange(base.weightKg, latest.weightKg, unit)
                    Text(
                        tr("$change since ${base.date.label(today)}", "$change desde ${base.date.label(today)}"),
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colors.inkSecondary
                    )
                }
            }
        }
    }

    if (showSheet) {
        BodyWeightSheet(entries, unit, today, onSave, onDelete, onDismiss = { showSheet = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BodyWeightSheet(
    entries: List<BodyWeight>,
    unit: WeightUnit,
    today: LocalDate,
    onSave: (BodyWeight) -> Unit,
    onDelete: (BodyWeight) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = KovaTheme.colors
    val focus = LocalFocusManager.current
    var date by remember { mutableStateOf(today) }
    val existing = entries.firstOrNull { it.date == date }
    var text by remember(date, existing, unit) {
        mutableStateOf(existing?.let { WeightFormatter.formatNumber(bodyWeightDisplay(it.weightKg, unit)) }.orEmpty())
    }
    val kg = text.toDoubleOrNull()?.let { WeightFormatter.displayToKg(it, unit) }?.takeIf { it in MIN_KG..MAX_KG }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding(),
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp)
        ) {
            item {
                Text(
                    tr("Body weight", "Peso corporal"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.inkPrimary
                )
                if (entries.size > 1) {
                    Spacer(Modifier.height(14.dp))
                    BodyWeightChart(entries, unit, today)
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { date = date.minusDays(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, tr("Previous day", "Día anterior"), tint = colors.inkPrimary)
                    }
                    Text(
                        date.label(today),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { date = date.plusDays(1) }, enabled = date < today) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            tr("Next day", "Día siguiente"),
                            tint = if (date < today) colors.inkPrimary else colors.inkTertiary
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { raw ->
                        val clean = raw.replace(',', '.').filter { it.isDigit() || it == '.' }.take(5)
                        if (clean.count { it == '.' } <= 1) text = clean
                    },
                    label = { Text(tr("Weight", "Peso")) },
                    placeholder = {
                        entries.lastOrNull()?.let { Text(WeightFormatter.formatNumber(bodyWeightDisplay(it.weightKg, unit))) }
                    },
                    suffix = { Text(unit.label, color = colors.inkSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        focusedLabelColor = colors.accentText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                KovaPrimaryButton(
                    text = tr("Save", "Guardar"),
                    enabled = kg != null,
                    onClick = {
                        kg?.let { onSave(BodyWeight(date.toEpochDay(), it)) }
                        focus.clearFocus()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (existing != null) {
                    TextButton(onClick = { onDelete(existing) }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Delete this entry", "Borrar este registro"), color = colors.danger)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            items(entries.asReversed(), key = { it.dateEpochDay }) { entry ->
                Row(
                    Modifier.fillMaxWidth().clickable { date = entry.date }.padding(vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        entry.date.label(today),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (entry.date == date) colors.accentText else colors.inkSecondary
                    )
                    Text(
                        formatBodyWeight(entry.weightKg, unit),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = colors.inkPrimary
                    )
                }
            }
        }
    }
}

/** Line over real time: a two-week gap looks like one. Tap or drag to read any entry. */
@Composable
private fun BodyWeightChart(entries: List<BodyWeight>, unit: WeightUnit, today: LocalDate) {
    val colors = KovaTheme.colors
    val lineColor = if (colors.isDark) colors.accent else colors.accentText
    var selected by remember(entries) { mutableIntStateOf(entries.lastIndex) }
    val first = entries.first()
    val span = (entries.last().dateEpochDay - first.dateEpochDay).toFloat()
    val fractions = remember(entries) { entries.map { (it.dateEpochDay - first.dateEpochDay) / span } }
    val low = entries.minOf { it.weightKg }
    val high = entries.maxOf { it.weightKg }
    // At least 1 kg of range, so normal daily changes do not look dramatic.
    val pad = maxOf((high - low) * 0.15, (1.0 - (high - low)) / 2, 0.1)
    val point = entries[selected]

    fun select(x: Float, width: Int) {
        val target = x / width
        selected = fractions.indices.minBy { abs(fractions[it] - target) }
    }

    Column {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                formatBodyWeight(point.weightKg, unit),
                style = MaterialTheme.typography.headlineMedium.tabular(),
                color = colors.inkPrimary
            )
            Text(
                point.date.label(today),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp)
                .semantics {
                    contentDescription = tr("Body weight chart", "Gráfica de peso corporal")
                }
                .pointerInput(entries) { detectTapGestures { select(it.x, size.width) } }
                .pointerInput(entries) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        select(change.position.x, size.width)
                    }
                }
                .drawWithCache {
                    val coords = entries.mapIndexed { i, entry ->
                        Offset(
                            size.width * fractions[i],
                            size.height * ((high + pad - entry.weightKg) / (high - low + 2 * pad)).toFloat()
                        )
                    }
                    val curve = buildSmoothBezierPath(coords)
                    val stroke = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind {
                        for (row in 0..2) {
                            val y = size.height * row / 2
                            drawLine(colors.border, Offset(0f, y), Offset(size.width, y))
                        }
                        drawPath(curve, lineColor, style = stroke)
                        val focus = coords[selected]
                        drawCircle(colors.surface, 7.dp.toPx(), focus)
                        drawCircle(lineColor, 5.dp.toPx(), focus)
                    }
                }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(first.date.label(today), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
            Text(entries.last().date.label(today), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
        }
    }
}
