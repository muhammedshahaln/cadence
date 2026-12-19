package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ActivityBlock
import com.example.data.DateKeys
import com.example.data.GoalTarget
import com.example.data.UserPrefs
import com.example.ui.components.HairlineProgressBar
import com.example.ui.components.LuxuryProgressRing
import com.example.ui.components.categoryAccentColor
import com.example.viewmodel.AnalyticsSnapshot
import kotlin.math.roundToInt

@Composable
fun DailyPlannerScreen(
    selectedDateKey: String,
    activities: List<ActivityBlock>,
    prefs: UserPrefs,
    analytics: AnalyticsSnapshot,
    mainWeeklyTarget: GoalTarget?,
    onSelectDate: (String) -> Unit,
    onShiftDay: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onAddActivityAtHour: (Int) -> Unit,
    onEditActivity: (ActivityBlock) -> Unit,
    onToggleComplete: (ActivityBlock) -> Unit,
    onToggleReminder: (ActivityBlock) -> Unit,
    onOpenPreferences: () -> Unit,
    onOpenTargets: () -> Unit,
    modifier: Modifier = Modifier
) {
    val weekDays = DateKeys.weekDaysFor(selectedDateKey)
    val todayKey = DateKeys.todayKey()
    val dayActivities = activities.filter { it.dateKey == selectedDateKey }
    val byHour = dayActivities.groupBy { it.hour.toInt() }
    val startHour = prefs.dayStartHour.toInt().coerceIn(0, 12)
    val endHour = prefs.dayEndHour.toInt().coerceIn(maxOf(13, startHour + 1), 23)
    val hours = (startHour..endHour).toList()

    val goalMinutes = (prefs.dailyGoalHours * 60L).coerceAtLeast(60L)
    val dayCompletion = (analytics.todayCompletedMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    val currentHourNow = if (selectedDateKey == todayKey) DateKeys.currentHour() else -1

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Editorial Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedDateKey == todayKey) "TODAY · DAILY ATELIER" else DateKeys.dayOfWeekShort(selectedDateKey),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        letterSpacing = 1.6.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = DateKeys.headerDateLabel(selectedDateKey),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedDateKey != todayKey) {
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onJumpToday),
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "TODAY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenPreferences,
                        modifier = Modifier.testTag("planner_preferences_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Schedule preferences",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }

        // 7-Day Horizontal Luxury Strip
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onShiftDay(-7) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Previous week",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        weekDays.forEach { dk ->
                            val selected = dk == selectedDateKey
                            val isToday = dk == todayKey
                            val count = activities.count { it.dateKey == dk }
                            val doneAll = count > 0 && activities.filter { it.dateKey == dk }.all { it.completed }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .clickable { onSelectDate(dk) }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = DateKeys.dayOfWeekShort(dk).take(1),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = DateKeys.dayOfMonthNumber(dk).toString(),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (selected || isToday) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else if (isToday) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                count == 0 -> androidx.compose.ui.graphics.Color.Transparent
                                                selected -> MaterialTheme.colorScheme.secondaryContainer
                                                doneAll -> MaterialTheme.colorScheme.tertiary
                                                else -> MaterialTheme.colorScheme.secondary
                                            }
                                        )
                                )
                            }
                        }
                    }
                    IconButton(onClick = { onShiftDay(7) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Next week",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Daily Focus & Anchor KPI Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    LuxuryProgressRing(
                        progress = dayCompletion,
                        centerLabel = "${(dayCompletion * 100f).roundToInt()}%",
                        centerCaption = "Goal",
                        ringSize = 96.dp,
                        strokeWidth = 5.dp,
                        sweepColor = MaterialTheme.colorScheme.secondary
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MiniKpi("COMPLETED", DateKeys.formatDuration(analytics.todayCompletedMinutes))
                            MiniKpi("PLANNED", DateKeys.formatDuration(analytics.todayPlannedMinutes))
                            MiniKpi("GOAL", "${prefs.dailyGoalHours}h")
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.8.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenTargets)
                                .padding(vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "WEEKLY ANCHOR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = if (mainWeeklyTarget != null) "${(mainWeeklyTarget.fraction * 100f).roundToInt()}%" else "ADD",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = mainWeeklyTarget?.title ?: "Set your main target for this week",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (mainWeeklyTarget != null) {
                                Spacer(modifier = Modifier.height(5.dp))
                                HairlineProgressBar(progress = mainWeeklyTarget.fraction, height = 3.dp)
                            }
                        }
                    }
                }
            }
        }

        // Section Label
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "HOURLY SCHEDULE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.6.sp
                )
                Text(
                    text = "${analytics.todayCompletedCount}/${analytics.todayTotalCount} completed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        // Hour-by-Hour Timeline
        items(hours, key = { it }) { hour ->
            val hourBlocks = byHour[hour].orEmpty()
            val isNow = hour == currentHourNow
            HourlyRow(
                hour = hour,
                isCurrentHour = isNow,
                blocks = hourBlocks,
                onAddAtHour = { onAddActivityAtHour(hour) },
                onEditActivity = onEditActivity,
                onToggleComplete = onToggleComplete,
                onToggleReminder = onToggleReminder
            )
        }
    }
}

@Composable
private fun MiniKpi(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun HourlyRow(
    hour: Int,
    isCurrentHour: Boolean,
    blocks: List<ActivityBlock>,
    onAddAtHour: () -> Unit,
    onEditActivity: (ActivityBlock) -> Unit,
    onToggleComplete: (ActivityBlock) -> Unit,
    onToggleReminder: (ActivityBlock) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        // Hour margin
        Column(
            modifier = Modifier
                .width(56.dp)
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = DateKeys.formatHourLabel(hour),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isCurrentHour) FontWeight.Bold else FontWeight.Normal,
                    letterSpacing = 0.4.sp
                ),
                color = if (isCurrentHour) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isCurrentHour) {
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(1.5.dp)
                        .background(MaterialTheme.colorScheme.secondary)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (blocks.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onAddAtHour)
                        .testTag("hour_slot_$hour"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCurrentHour) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 0.75.dp,
                        color = if (isCurrentHour) MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isCurrentHour) "Current hour · plan focus" else "Open hour",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isCurrentHour) 0.9f else 0.55f)
                        )
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Add activity at ${DateKeys.formatHourLabel(hour)}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else {
                blocks.forEach { block ->
                    ActivityBlockCard(
                        block = block,
                        onClick = { onEditActivity(block) },
                        onToggleComplete = { onToggleComplete(block) },
                        onToggleReminder = { onToggleReminder(block) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityBlockCard(
    block: ActivityBlock,
    onClick: () -> Unit,
    onToggleComplete: () -> Unit,
    onToggleReminder: () -> Unit
) {
    val accent = categoryAccentColor(block.categoryEnum)
    val startStr = DateKeys.formatTime(block.hour.toInt(), block.minute.toInt())
    val endTotal = block.endTotalMinutes
    val endStr = DateKeys.formatTime((endTotal / 60) % 24, endTotal % 60)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("activity_card_${block.id}"),
        shape = RoundedCornerShape(16.dp),
        color = if (block.completed) MaterialTheme.colorScheme.surfaceContainerLow
        else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = 1.dp,
            color = if (block.completed) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 0.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .padding(start = 12.dp)
                    .width(3.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (block.completed) MaterialTheme.colorScheme.tertiary else accent)
            )
            IconButton(
                onClick = onToggleComplete,
                modifier = Modifier.testTag("toggle_activity_${block.id}")
            ) {
                Icon(
                    imageVector = if (block.completed) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (block.completed) "Mark incomplete" else "Mark complete",
                    tint = if (block.completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = block.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (block.completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (block.completed) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$startStr–$endStr · ${DateKeys.formatDuration(block.durationMinutes)} · ${block.categoryEnum.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (block.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = block.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onToggleReminder) {
                Icon(
                    imageVector = if (block.reminderEnabled) Icons.Filled.Notifications else Icons.Outlined.NotificationsOff,
                    contentDescription = if (block.reminderEnabled) "Disable reminder" else "Enable reminder",
                    tint = if (block.reminderEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
