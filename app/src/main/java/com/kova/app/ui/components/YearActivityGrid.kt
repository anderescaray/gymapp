package com.kova.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.kova.app.appLocale
import com.kova.app.domain.logic.CalendarEvaluator
import com.kova.app.tr
import com.kova.app.ui.theme.KovaTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

// Six months span at most 28 Monday-to-Sunday columns.
private const val COLUMNS = 28

// Seven day rows plus space for the month labels, in cell units.
private const val LABEL_ROWS = 1.8f

/** A year of training days, split into two halves so every day fits on a phone without scrolling. */
@Composable
fun YearActivityGrid(
    year: Int,
    trainedDates: Set<LocalDate>,
    today: LocalDate,
    onSelectMonth: (YearMonth) -> Unit,
    modifier: Modifier = Modifier
) {
    val trainedCount = trainedDates.count { it.year == year }
    val description = tr("$year activity. Days trained: $trainedCount", "Actividad de $year. Días entrenados: $trainedCount")
    Column(
        modifier = modifier.semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HalfYearGrid(YearMonth.of(year, 1), trainedDates, today, onSelectMonth)
        HalfYearGrid(YearMonth.of(year, 7), trainedDates, today, onSelectMonth)
    }
}

@Composable
private fun HalfYearGrid(
    firstMonth: YearMonth,
    trainedDates: Set<LocalDate>,
    today: LocalDate,
    onSelectMonth: (YearMonth) -> Unit
) {
    val colors = KovaTheme.colors
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.bodySmall.copy(color = colors.inkSecondary)
    val monthFormatter = DateTimeFormatter.ofPattern("MMM", appLocale)
    val currentOnSelectMonth by rememberUpdatedState(onSelectMonth)

    val firstDay = firstMonth.atDay(1)
    val lastDay = firstMonth.plusMonths(5).atEndOfMonth()
    val gridStart = CalendarEvaluator.weekStart(firstDay)

    Canvas(
        Modifier
            .fillMaxWidth()
            .aspectRatio(COLUMNS / (7 + LABEL_ROWS))
            .pointerInput(firstMonth) {
                detectTapGestures { tap ->
                    val cell = size.width / COLUMNS.toFloat()
                    val row = (tap.y / cell - LABEL_ROWS).toInt().coerceIn(0, 6)
                    val date = gridStart.plusDays((tap.x / cell).toInt() * 7L + row)
                    currentOnSelectMonth(YearMonth.from(date.coerceIn(firstDay, lastDay)))
                }
            }
    ) {
        val cell = size.width / COLUMNS
        val square = cell * 0.8f
        val corner = CornerRadius(square * 0.28f)
        val ring = 1.5.dp.toPx()

        fun column(date: LocalDate) = ChronoUnit.DAYS.between(gridStart, date) / 7

        repeat(6) { offset ->
            val month = firstMonth.plusMonths(offset.toLong())
            val label = month.format(monthFormatter).take(3).replaceFirstChar { it.uppercase() }
            drawText(textMeasurer.measure(label, labelStyle), topLeft = Offset(column(month.atDay(1)) * cell, 0f))
        }

        var date = firstDay
        while (!date.isAfter(lastDay)) {
            val topLeft = Offset(column(date) * cell, (LABEL_ROWS + date.dayOfWeek.value - 1) * cell)
            val trained = date in trainedDates
            drawRoundRect(
                color = when {
                    trained -> colors.accent
                    date.isAfter(today) -> colors.surfaceTonal
                    else -> colors.border
                },
                topLeft = topLeft,
                size = Size(square, square),
                cornerRadius = corner
            )
            if (date == today && !trained) {
                drawRoundRect(
                    color = colors.accentText,
                    topLeft = topLeft + Offset(ring / 2, ring / 2),
                    size = Size(square - ring, square - ring),
                    cornerRadius = corner,
                    style = Stroke(ring)
                )
            }
            date = date.plusDays(1)
        }
    }
}
