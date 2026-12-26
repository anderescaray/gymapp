package com.kova.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.kova.app.ui.theme.tabular
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val cellSize = 15.dp
private val squareSize = 12.dp

// Space for the weekday initials, in cell units.
private const val HEADER_ROWS = 1.5f

/** A year of training days in one vertical strip: one row per week, Monday to Sunday. */
@Composable
fun YearActivityCard(
    year: Int,
    trainedDates: Set<LocalDate>,
    today: LocalDate,
    onSelectYear: (Int) -> Unit,
    onSelectMonth: (YearMonth) -> Unit
) {
    val colors = KovaTheme.colors
    val trainedCount = trainedDates.count { it.year == year }
    KovaCard(contentPadding = PaddingValues(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            YearArrow(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, tr("Previous year", "Año anterior")) { onSelectYear(year - 1) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$year", style = MaterialTheme.typography.titleLarge.tabular(), color = colors.inkPrimary)
                Text(daysLabel(trainedCount), style = MaterialTheme.typography.bodySmall.tabular(), color = colors.accentText)
            }
            YearArrow(Icons.AutoMirrored.Rounded.KeyboardArrowRight, tr("Next year", "Año siguiente")) { onSelectYear(year + 1) }
        }
        Spacer(Modifier.height(18.dp))
        YearGrid(year, trainedCount, trainedDates, today, onSelectMonth)
    }
}

private fun daysLabel(count: Int) =
    if (count == 1) tr("1 day", "1 día") else tr("$count days", "$count días")

@Composable
private fun YearArrow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = KovaTheme.colors
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(colors.surfaceTonal)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = colors.inkPrimary)
    }
}

@Composable
private fun YearGrid(
    year: Int,
    trainedCount: Int,
    trainedDates: Set<LocalDate>,
    today: LocalDate,
    onSelectMonth: (YearMonth) -> Unit
) {
    val colors = KovaTheme.colors
    val textMeasurer = rememberTextMeasurer()
    val weekdayStyle = MaterialTheme.typography.labelSmall
    val monthStyle = MaterialTheme.typography.bodyMedium
    val countStyle = MaterialTheme.typography.bodySmall.tabular()
    val monthFormatter = DateTimeFormatter.ofPattern("LLLL", appLocale)
    val currentOnSelectMonth by rememberUpdatedState(onSelectMonth)

    val firstDay = LocalDate.of(year, 1, 1)
    val lastDay = LocalDate.of(year, 12, 31)
    val gridStart = CalendarEvaluator.weekStart(firstDay)
    fun row(date: LocalDate) = (ChronoUnit.DAYS.between(gridStart, date) / 7).toInt()

    val description = tr("$year activity. Days trained: $trainedCount", "Actividad de $year. Días entrenados: $trainedCount")
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(cellSize * (row(lastDay) + 1 + HEADER_ROWS))
            .semantics { contentDescription = description }
            .pointerInput(year) {
                detectTapGestures { tap ->
                    val cell = cellSize.toPx()
                    val week = (tap.y / cell - HEADER_ROWS).toInt()
                    // Taps on the month names count as that week's Sunday.
                    val weekday = (tap.x / cell).toInt().coerceIn(0, 6)
                    val date = gridStart.plusDays(week * 7L + weekday)
                    currentOnSelectMonth(YearMonth.from(date.coerceIn(firstDay, lastDay)))
                }
            }
    ) {
        val cell = cellSize.toPx()
        val square = squareSize.toPx()
        val corner = CornerRadius(3.5.dp.toPx())
        val ring = 1.5.dp.toPx()
        val header = HEADER_ROWS * cell
        val labelX = 7 * cell + 16.dp.toPx()

        tr("MTWTFSS", "LMXJVSD").forEachIndexed { index, initial ->
            val text = textMeasurer.measure(initial.toString(), weekdayStyle)
            drawText(text, color = colors.inkTertiary, topLeft = Offset(index * cell + (square - text.size.width) / 2, 0f))
        }

        for (monthNumber in 1..12) {
            val month = YearMonth.of(year, monthNumber)
            val centerY = header + row(month.atDay(1)) * cell + square / 2
            val name = textMeasurer.measure(month.format(monthFormatter).replaceFirstChar { it.uppercase() }, monthStyle)
            val nameColor = when {
                month == YearMonth.from(today) -> colors.accentText
                month.atDay(1).isAfter(today) -> colors.inkTertiary
                else -> colors.inkPrimary
            }
            drawText(name, color = nameColor, topLeft = Offset(labelX, centerY - name.size.height / 2))

            val monthCount = trainedDates.count { YearMonth.from(it) == month }
            if (monthCount > 0) {
                val count = textMeasurer.measure(daysLabel(monthCount), countStyle)
                drawText(count, color = colors.inkSecondary, topLeft = Offset(size.width - count.size.width, centerY - count.size.height / 2))
            }
        }

        var date = firstDay
        while (!date.isAfter(lastDay)) {
            val topLeft = Offset((date.dayOfWeek.value - 1) * cell, header + row(date) * cell)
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
