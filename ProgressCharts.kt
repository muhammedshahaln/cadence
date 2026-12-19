package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DateKeys
import com.example.viewmodel.CategoryShare
import com.example.viewmodel.DayBarPoint
import kotlin.math.roundToInt

@Composable
fun LuxuryProgressRing(
    progress: Float,
    centerLabel: String,
    centerCaption: String,
    modifier: Modifier = Modifier,
    ringSize: Dp = 112.dp,
    strokeWidth: Dp = 6.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    sweepColor: Color = MaterialTheme.colorScheme.secondary
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 180f),
        label = "ring_progress"
    )
    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animated > 0.005f) {
                drawArc(
                    color = sweepColor,
                    startAngle = -90f,
                    sweepAngle = animated * 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = centerCaption.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun WeeklyArchitecturalBarChart(
    bars: List<DayBarPoint>,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxHours = maxOf(bars.maxOfOrNull { maxOf(it.plannedHours, it.completedHours) } ?: 1f, 4f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerLow
    val plannedColor = MaterialTheme.colorScheme.outlineVariant
    val completedColor = MaterialTheme.colorScheme.primary
    val activeAccent = MaterialTheme.colorScheme.secondary

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEach { bar ->
                val isSelected = bar.dateKey == selectedDateKey
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectDate(bar.dateKey) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (bar.completedHours > 0.05f) {
                        Text(
                            text = "${bar.completedHours.roundToInt()}h",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    } else {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    Canvas(
                        modifier = Modifier
                            .width(18.dp)
                            .height(92.dp)
                    ) {
                        val r = size.width / 2f
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = CornerRadius(r, r)
                        )
                        val plannedH = (bar.plannedHours / maxHours).coerceIn(0f, 1f) * size.height
                        if (plannedH > 2f) {
                            drawRoundRect(
                                color = plannedColor,
                                topLeft = Offset(0f, size.height - plannedH),
                                size = Size(size.width, plannedH),
                                cornerRadius = CornerRadius(r, r)
                            )
                        }
                        val doneH = (bar.completedHours / maxHours).coerceIn(0f, 1f) * size.height
                        if (doneH > 2f) {
                            drawRoundRect(
                                color = if (isSelected) activeAccent else completedColor,
                                topLeft = Offset(0f, size.height - doneH),
                                size = Size(size.width, doneH),
                                cornerRadius = CornerRadius(r, r)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = bar.dayShort,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                    if (isSelected) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(activeAccent)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendSwatch(completedColor, "Completed")
            LegendSwatch(plannedColor, "Planned")
            LegendSwatch(activeAccent, "Selected")
        }
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun CategoryBreakdownChart(
    shares: List<CategoryShare>,
    modifier: Modifier = Modifier
) {
    if (shares.isEmpty()) {
        Text(
            text = "Complete or plan hourly blocks this week to reveal your time pillar distribution.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
        return
    }
    val colors = shares.map { categoryAccentColor(it.category) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
        ) {
            var xOffset = 0f
            val gap = 3.dp.toPx()
            shares.forEachIndexed { index, share ->
                val segWidth = (size.width * share.fraction - if (index < shares.lastIndex) gap else 0f).coerceAtLeast(2f)
                drawRoundRect(
                    color = colors[index],
                    topLeft = Offset(xOffset, 0f),
                    size = Size(segWidth, size.height),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                )
                xOffset += segWidth + gap
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            shares.forEachIndexed { index, share ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(colors[index])
                        )
                        Text(
                            text = share.category.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = DateKeys.formatDuration(share.minutes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${(share.fraction * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyConsistencyHeatmap(
    monthKey: String,
    heatmap: Map<String, Float>,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val blanks = DateKeys.dayLeadingBlanks(monthKey)
    val days = DateKeys.daysInMonthKeys(monthKey)
    val totalCells = blanks + days.size
    val rows = (totalCells + 6) / 7
    val weekdayHeaders = listOf("M", "T", "W", "T", "F", "S", "S")

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            weekdayHeaders.forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        repeat(rows) { r ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(7) { c ->
                    val cellIdx = r * 7 + c
                    val dayIdx = cellIdx - blanks
                    if (dayIdx in days.indices) {
                        val dk = days[dayIdx]
                        val rate = heatmap[dk] ?: 0f
                        val isSelected = dk == selectedDateKey
                        val cellColor = when {
                            rate >= 0.85f -> MaterialTheme.colorScheme.primary
                            rate >= 0.50f -> MaterialTheme.colorScheme.secondary
                            rate > 0f -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f)
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        val textColor = when {
                            rate >= 0.50f -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(cellColor)
                                .clickable { onSelectDate(dk) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = DateKeys.dayOfMonthNumber(dk).toString(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = textColor
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
