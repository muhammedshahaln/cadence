package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DateKeys
import com.example.ui.components.CategoryBreakdownChart
import com.example.ui.components.EditorialSectionHeader
import com.example.ui.components.HairlineProgressBar
import com.example.ui.components.LuxuryProgressRing
import com.example.ui.components.MonthlyConsistencyHeatmap
import com.example.ui.components.WeeklyArchitecturalBarChart
import com.example.viewmodel.AnalyticsSnapshot
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(
    selectedDateKey: String,
    selectedMonthKey: String,
    analytics: AnalyticsSnapshot,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekCompletionRate = if (analytics.weeklyTotalPlannedHours <= 0f) 0f
    else (analytics.weeklyTotalCompletedHours / analytics.weeklyTotalPlannedHours).coerceIn(0f, 1f)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            EditorialSectionHeader(
                kicker = "Reflective Analytics",
                title = "Progress & Rhythm"
            )
        }

        // Top KPI Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    kicker = "STREAK",
                    value = "${analytics.activeStreakDays}",
                    unit = "days",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    kicker = "WEEKLY HRS",
                    value = String.format(Locale.US, "%.1f", analytics.weeklyTotalCompletedHours),
                    unit = "done",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    kicker = "PEAK HOUR",
                    value = analytics.peakHourLabel.substringBefore(":"),
                    unit = ":00",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Weekly Architectural Bar Chart
        item {
            LuxuryChartCard(
                kicker = "THIS WEEK",
                title = "Planned vs Completed Hours",
                trailing = "${(weekCompletionRate * 100f).roundToInt()}%"
            ) {
                WeeklyArchitecturalBarChart(
                    bars = analytics.weeklyBars,
                    selectedDateKey = selectedDateKey,
                    onSelectDate = onSelectDate
                )
            }
        }

        // Target Attainment Rings
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "TARGET ATTAINMENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            LuxuryProgressRing(
                                progress = analytics.weeklyTargetRate,
                                centerLabel = "${(analytics.weeklyTargetRate * 100f).roundToInt()}%",
                                centerCaption = "Weekly",
                                ringSize = 112.dp,
                                strokeWidth = 6.dp,
                                sweepColor = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${analytics.weeklyTargetsDone} of ${analytics.weeklyTargetsTotal} achieved",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            LuxuryProgressRing(
                                progress = analytics.monthlyTargetRate,
                                centerLabel = "${(analytics.monthlyTargetRate * 100f).roundToInt()}%",
                                centerCaption = "Monthly",
                                ringSize = 112.dp,
                                strokeWidth = 6.dp,
                                sweepColor = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${analytics.monthlyTargetsDone} of ${analytics.monthlyTargetsTotal} achieved",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.8.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Weekly execution pace",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.1f", analytics.weeklyTotalCompletedHours)} / ${String.format(Locale.US, "%.1f", analytics.weeklyTotalPlannedHours)} hrs",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    HairlineProgressBar(
                        progress = weekCompletionRate,
                        height = 4.dp,
                        fillColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Category Pillar Distribution
        item {
            LuxuryChartCard(
                kicker = "BALANCE",
                title = "Time Pillar Distribution"
            ) {
                CategoryBreakdownChart(shares = analytics.categoryBreakdown)
            }
        }

        // Monthly Consistency Heatmap
        item {
            LuxuryChartCard(
                kicker = "CONSISTENCY",
                title = DateKeys.monthLabel(selectedMonthKey)
            ) {
                MonthlyConsistencyHeatmap(
                    monthKey = selectedMonthKey,
                    heatmap = analytics.monthHeatmap,
                    selectedDateKey = selectedDateKey,
                    onSelectDate = onSelectDate
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    kicker: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = kicker,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 30.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun LuxuryChartCard(
    kicker: String,
    title: String,
    trailing: String? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = kicker,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (trailing != null) {
                    Text(
                        text = trailing,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            content()
        }
    }
}
