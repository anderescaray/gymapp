package com.kova.app.ui.components

import com.kova.app.tr
import com.kova.app.appLocale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.layout.fillMaxHeight
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kova.app.domain.logic.WeightFormatter
import com.kova.app.domain.model.ChartMetric
import com.kova.app.domain.model.ExerciseSessionPoint
import com.kova.app.domain.model.WeightUnit
import com.kova.app.ui.theme.KovaTheme
import com.kova.app.ui.theme.tabular
import java.time.format.DateTimeFormatter

private val shortDateFormatter get() = DateTimeFormatter.ofPattern("d MMM", appLocale)
private val fullDateFormatter get() = DateTimeFormatter.ofPattern("d MMM yyyy", appLocale)

@Composable
fun InteractiveProgressChart(
    points: List<ExerciseSessionPoint>,
    metric: ChartMetric,
    prIndex: Int?,
    unit: WeightUnit,
    isBodyweightExercise: Boolean,
    isPureBodyweightSeries: Boolean,
    showRoutineTag: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = KovaTheme.colors
    val haptics = LocalHapticFeedback.current

    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(190.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tr("Complete a session to see your progress here", "Completa sesiones para ver tu evolución aquí"),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkTertiary
            )
        }
        return
    }

    val selection = remember(points) { mutableIntStateOf(points.lastIndex) }
    val safeSelected = selection.intValue
    val values = remember(points, metric, isPureBodyweightSeries) {
        points.map { it.valueFor(metric, isPureBodyweightSeries) }
    }
    val low = remember(values) { values.minOrNull() ?: 0.0 }
    val high = remember(values) { values.maxOrNull() ?: 0.0 }
    val padding = maxOf(0.5, (high - low) * 0.18)
    val floor = (low - padding).coerceAtLeast(0.0)
    val ceiling = high + padding
    val previous = values.getOrNull(safeSelected - 1)
    val delta = previous?.takeIf { it > 0 }?.let { (values[safeSelected] / it - 1) * 100 }
    fun select(index: Int) {
        if (selection.intValue != index) {
            selection.intValue = index
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    val selectedPoint = points[safeSelected]
    val selectedValueText = formatChartValue(
        rawValue = selectedPoint.valueFor(metric, isPureBodyweightSeries),
        metric = metric,
        unit = unit,
        isBodyweightExercise = isBodyweightExercise,
        isPureBodyweightSeries = isPureBodyweightSeries
    )
    val isSelectedPr = prIndex == safeSelected && points.size >= 2

    val lineColor = if (colors.isDark) colors.accent else colors.accentText
    val title = when (metric) {
        ChartMetric.ESTIMATED_1RM -> tr("Estimated 1RM", "1RM estimado")
        ChartMetric.MAX_WEIGHT -> if (isBodyweightExercise) tr("Max added weight", "Lastre máximo") else tr("Max weight", "Peso máximo")
        ChartMetric.TOTAL_VOLUME -> if (isPureBodyweightSeries) tr("Total reps", "Repeticiones totales") else tr("Volume", "Volumen")
        ChartMetric.BEST_REPS -> tr("Most reps in one set", "Repeticiones en la mejor serie")
    }
    val date = selectedPoint.date.format(fullDateFormatter)
    Column(modifier = modifier.fillMaxWidth()) {
        Text("$title · $date", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                selectedValueText,
                style = MaterialTheme.typography.headlineMedium.tabular().copy(fontWeight = FontWeight.Bold),
                color = colors.inkPrimary,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isSelectedPr) {
                KovaStatusPill("PR", containerColor = colors.warningSoft, contentColor = colors.warning)
            }
        }
        val comparison = when {
            points.size == 1 -> tr("First session logged", "Primera sesión registrada")
            previous == null -> tr("Start of period", "Inicio del periodo")
            delta == null -> tr("Previous · ", "Anterior · ") + formatChartValue(previous, metric, unit, isBodyweightExercise, isPureBodyweightSeries)
            delta == 0.0 -> tr("No change from previous session", "Sin cambios respecto a la anterior")
            else -> String.format(appLocale, tr("%+.1f%% vs previous session", "%+.1f %% respecto a la anterior"), delta)
        }
        Text(comparison, style = MaterialTheme.typography.bodySmall.tabular(),
            color = if (delta != null && delta > 0) colors.accentText else colors.inkSecondary)

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().height(166.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                Modifier.fillMaxHeight(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                for (tick in listOf(ceiling, (ceiling + floor) / 2, floor)) {
                    Text(
                        formatCompactAxisValue(tick, metric, unit, isBodyweightExercise, isPureBodyweightSeries),
                        style = MaterialTheme.typography.bodySmall.tabular(), color = colors.inkTertiary
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight().padding(end = 10.dp, top = 9.dp, bottom = 9.dp)
                .semantics {
                    contentDescription = "$title, $date, $selectedValueText"
                    if (points.size > 1) {
                        progressBarRangeInfo = ProgressBarRangeInfo(safeSelected.toFloat(), 0f..points.lastIndex.toFloat(), points.size - 2)
                        setProgress {
                            select(it.roundToInt().coerceIn(points.indices))
                            true
                        }
                    }
                }
                .pointerInput(selection, points.size) {
                    detectTapGestures { select(findNearestIndex(it.x, size.width.toFloat(), points.size)) }
                }
                .pointerInput(selection, points.size) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        select(findNearestIndex(change.position.x, size.width.toFloat(), points.size))
                    }
                }
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val coords = values.mapIndexed { i, v ->
                        Offset(if (values.size == 1) w / 2 else w * i / values.lastIndex,
                            h * ((ceiling - v) / (ceiling - floor)).toFloat())
                    }
                    val curve = buildSmoothBezierPath(coords)
                    val area = Path().apply {
                        addPath(curve)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    val wash = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.30f), lineColor.copy(alpha = 0f)))
                    val stroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val dashed = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
                    val peak = prIndex?.takeIf { coords.size > 1 }?.let { coords.getOrNull(it) }
                    onDrawBehind {
                        for (row in 0..4) {
                            val y = h * row / 4
                            drawLine(colors.border, Offset(0f, y), Offset(w, y), pathEffect = dashed)
                        }
                        if (coords.size > 1) {
                            drawPath(area, wash)
                            drawPath(curve, lineColor, style = stroke)
                            if (coords.size <= 16) coords.forEach {
                                drawCircle(lineColor, 3.dp.toPx(), it)
                                drawCircle(colors.surface, 1.5.dp.toPx(), it)
                            }
                        }
                        if (peak != null) {
                            drawCircle(colors.surface, 6.dp.toPx(), peak)
                            drawCircle(colors.warning, 4.dp.toPx(), peak)
                        }
                        val focus = coords[selection.intValue]
                        val tint = if (focus == peak) colors.warning else lineColor
                        drawLine(tint.copy(alpha = .55f), Offset(focus.x, 0f), Offset(focus.x, h), 1.dp.toPx())
                        drawCircle(tint.copy(alpha = .18f), 11.dp.toPx(), focus)
                        drawCircle(colors.surface, 7.dp.toPx(), focus)
                        drawCircle(tint, 5.dp.toPx(), focus)
                    }
                })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().date.format(shortDateFormatter), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
            if (points.size > 1) {
                Text("${safeSelected + 1} / ${points.size}", style = MaterialTheme.typography.labelMedium.tabular(), color = colors.accentText)
                Text(points.last().date.format(shortDateFormatter), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
            }
        }
        Spacer(Modifier.height(12.dp))
        val routine = if (showRoutineTag) selectedPoint.routineDayName else ""
        val count = selectedPoint.sets.size
        Text(
            listOf(routine, if (count == 1) tr("1 set", "1 serie") else tr("$count sets", "$count series"), tr("Best: ${selectedPoint.bestSetDescription}", "Mejor: ${selectedPoint.bestSetDescription}"))
                .filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall.tabular(), color = colors.inkSecondary
        )
    }
}

internal fun findNearestIndex(touchX: Float, width: Float, count: Int): Int {
    if (count <= 1 || width <= 0f) return 0
    return ((touchX / width).coerceIn(0f, 1f) * (count - 1)).roundToInt()
}

internal fun buildSmoothBezierPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 0 until points.lastIndex) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val controlX = (p0.x + p1.x) / 2f
        path.cubicTo(
            controlX, p0.y,
            controlX, p1.y,
            p1.x, p1.y
        )
    }
    return path
}

private fun formatChartValue(
    rawValue: Double,
    metric: ChartMetric,
    unit: WeightUnit,
    isBodyweightExercise: Boolean,
    isPureBodyweightSeries: Boolean
): String = when (metric) {
    ChartMetric.ESTIMATED_1RM -> when {
        isPureBodyweightSeries -> "${rawValue.toInt()} reps"
        isBodyweightExercise -> "${WeightFormatter.formatNumber(WeightFormatter.kgToDisplay(rawValue, unit))} ${unit.label} (est.)"
        else -> "${WeightFormatter.formatNumber(WeightFormatter.kgToDisplay(rawValue, unit))} ${unit.label}"
    }
    ChartMetric.MAX_WEIGHT -> {
        WeightFormatter.formatWeight(rawValue, unit, isBodyweightExercise)
    }
    ChartMetric.TOTAL_VOLUME -> {
        if (isPureBodyweightSeries) tr("${rawValue.toInt()} total reps", "${rawValue.toInt()} reps tot.")
        else if (isBodyweightExercise && rawValue <= 0.01) tr("BW", "PC")
        else WeightFormatter.formatVolume(rawValue, unit)
    }
    ChartMetric.BEST_REPS -> "${rawValue.toInt()} reps"
}

private fun formatCompactAxisValue(
    rawValue: Double,
    metric: ChartMetric,
    unit: WeightUnit,
    isBodyweightExercise: Boolean,
    isPureBodyweightSeries: Boolean
): String = when (metric) {
    ChartMetric.ESTIMATED_1RM -> {
        if (isPureBodyweightSeries) WeightFormatter.formatNumber(rawValue)
        else WeightFormatter.formatNumber(WeightFormatter.kgToDisplay(rawValue, unit))
    }
    ChartMetric.MAX_WEIGHT -> {
        val num = WeightFormatter.formatNumber(WeightFormatter.kgToDisplay(rawValue, unit))
        if (isBodyweightExercise && rawValue > 0.01) "+$num" else num
    }
    ChartMetric.TOTAL_VOLUME -> {
        if (isPureBodyweightSeries) {
            WeightFormatter.formatNumber(rawValue)
        } else {
            val disp = WeightFormatter.kgToDisplay(rawValue, unit)
            if (disp >= 1000.0) String.format(appLocale, "%.1fk", disp / 1000.0)
            else WeightFormatter.formatNumber(disp)
        }
    }
    ChartMetric.BEST_REPS -> WeightFormatter.formatNumber(rawValue)
}
