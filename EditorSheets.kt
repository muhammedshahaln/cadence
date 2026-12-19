package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.example.data.ActivityBlock
import com.example.data.ActivityCategory
import com.example.data.DateKeys
import com.example.data.GoalTarget
import com.example.data.ReminderItem
import com.example.data.TargetHorizon
import com.example.data.UserPrefs
import com.example.data.WeekdayCode
import com.example.ui.components.LuxuryCategoryPill
import com.example.ui.components.LuxurySegmentedSwitch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityEditorSheet(
    initial: ActivityBlock,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (ActivityBlock) -> Unit,
    onDelete: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initial) { mutableStateOf(initial.title) }
    var notes by remember(initial) { mutableStateOf(initial.notes) }
    var hour by remember(initial) { mutableIntStateOf(initial.hour.toInt()) }
    var minute by remember(initial) { mutableIntStateOf(initial.minute.toInt()) }
    var duration by remember(initial) { mutableLongStateOf(initial.durationMinutes) }
    var category by remember(initial) { mutableStateOf(initial.categoryEnum) }
    var reminderEnabled by remember(initial) { mutableStateOf(initial.reminderEnabled) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SheetHeader(
                kicker = initial.dateKey,
                title = if (initial.id.isBlank()) "Schedule Hour" else "Edit Block",
                showDelete = initial.id.isNotBlank(),
                onDelete = { onDelete(initial.id) }
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 120) title = it },
                label = { Text("Activity title") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("activity_title_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 400) notes = it },
                label = { Text("Notes or intention (optional)") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Time Steppers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StepperField(
                    label = "START HOUR",
                    valueText = DateKeys.formatHourLabel(hour),
                    onMinus = { hour = (hour + 23) % 24 },
                    onPlus = { hour = (hour + 1) % 24 },
                    modifier = Modifier.weight(1f)
                )
                StepperField(
                    label = "MINUTE",
                    valueText = String.format(Locale.US, "%02d", minute),
                    onMinus = { minute = (minute + 45) % 60 },
                    onPlus = { minute = (minute + 15) % 60 },
                    modifier = Modifier.weight(1f)
                )
            }

            // Duration Chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "DURATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(30L, 45L, 60L, 90L, 120L, 180L).forEach { mins ->
                        val selected = duration == mins
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable { duration = mins },
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = DateKeys.formatDuration(mins),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Category Pills
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "TIME PILLAR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActivityCategory.entries.forEach { cat ->
                        LuxuryCategoryPill(
                            category = cat,
                            selected = category == cat,
                            onClick = { category = cat }
                        )
                    }
                }
            }

            // Reminder Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Notify at start time",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Sends a gentle local reminder",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { reminderEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.secondary,
                        checkedThumbColor = MaterialTheme.colorScheme.onSecondary
                    )
                )
            }

            SaveButton(
                label = if (initial.id.isBlank()) "Schedule Block" else "Save Changes",
                enabled = title.isNotBlank() && !isSaving,
                onClick = {
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            notes = notes.trim(),
                            hour = hour.toLong(),
                            minute = minute.toLong(),
                            durationMinutes = duration,
                            category = category.name,
                            reminderEnabled = reminderEnabled
                        )
                    )
                }
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetEditorSheet(
    initial: GoalTarget,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (GoalTarget) -> Unit,
    onDelete: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initial) { mutableStateOf(initial.title) }
    var description by remember(initial) { mutableStateOf(initial.description) }
    var horizon by remember(initial) { mutableStateOf(initial.horizonEnum) }
    var category by remember(initial) { mutableStateOf(initial.categoryEnum) }
    var currentStr by remember(initial) { mutableStateOf(initial.progressCurrent.toString()) }
    var goalStr by remember(initial) { mutableStateOf(initial.progressGoal.toString()) }
    var unit by remember(initial) { mutableStateOf(initial.unit) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SheetHeader(
                kicker = if (horizon == TargetHorizon.WEEKLY) "WEEKLY ANCHOR" else "MONTHLY ARC",
                title = if (initial.id.isBlank()) "New Main Target" else "Edit Target",
                showDelete = initial.id.isNotBlank(),
                onDelete = { onDelete(initial.id) }
            )

            LuxurySegmentedSwitch(
                leftLabel = "Weekly",
                rightLabel = "Monthly",
                isRightSelected = horizon == TargetHorizon.MONTHLY,
                onSelectLeft = { horizon = TargetHorizon.WEEKLY },
                onSelectRight = { horizon = TargetHorizon.MONTHLY }
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 120) title = it },
                label = { Text("Main target") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("target_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 400) description = it },
                label = { Text("Definition of success (optional)") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = currentStr,
                    onValueChange = { currentStr = it.filter(Char::isDigit).take(6) },
                    label = { Text("Current") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = goalStr,
                    onValueChange = { goalStr = it.filter(Char::isDigit).take(6) },
                    label = { Text("Goal") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { if (it.length <= 24) unit = it },
                    label = { Text("Unit") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.1f)
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActivityCategory.entries.forEach { cat ->
                    LuxuryCategoryPill(
                        category = cat,
                        selected = category == cat,
                        onClick = { category = cat }
                    )
                }
            }

            SaveButton(
                label = if (initial.id.isBlank()) "Anchor Target" else "Save Target",
                enabled = title.isNotBlank() && !isSaving,
                onClick = {
                    val goalVal = goalStr.toLongOrNull()?.coerceIn(1L, 100000L) ?: 1L
                    val curVal = currentStr.toLongOrNull()?.coerceIn(0L, 100000L) ?: 0L
                    val newPeriod = if (horizon == initial.horizonEnum && initial.periodKey.isNotBlank()) {
                        initial.periodKey
                    } else if (horizon == TargetHorizon.WEEKLY) {
                        DateKeys.weekKeyFor(DateKeys.todayKey())
                    } else {
                        DateKeys.monthKeyFor(DateKeys.todayKey())
                    }
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            description = description.trim(),
                            horizon = horizon.name,
                            periodKey = newPeriod,
                            category = category.name,
                            progressCurrent = curVal,
                            progressGoal = goalVal,
                            unit = unit.trim().ifBlank { "hrs" },
                            completed = curVal >= goalVal
                        )
                    )
                }
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderEditorSheet(
    initial: ReminderItem,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (ReminderItem) -> Unit,
    onDelete: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initial) { mutableStateOf(initial.title) }
    var note by remember(initial) { mutableStateOf(initial.note) }
    var hour by remember(initial) { mutableIntStateOf(initial.hour.toInt()) }
    var minute by remember(initial) { mutableIntStateOf(initial.minute.toInt()) }
    var enabled by remember(initial) { mutableStateOf(initial.enabled) }
    var selectedDays by remember(initial) { mutableStateOf(initial.repeatDays.toSet()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SheetHeader(
                kicker = "DAILY RITUAL",
                title = if (initial.id.isBlank()) "New Reminder" else "Edit Reminder",
                showDelete = initial.id.isNotBlank(),
                onDelete = { onDelete(initial.id) }
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 100) title = it },
                label = { Text("Ritual title") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reminder_title_input")
            )

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 250) note = it },
                label = { Text("Short prompt (optional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StepperField(
                    label = "HOUR",
                    valueText = DateKeys.formatHourLabel(hour),
                    onMinus = { hour = (hour + 23) % 24 },
                    onPlus = { hour = (hour + 1) % 24 },
                    modifier = Modifier.weight(1f)
                )
                StepperField(
                    label = "MINUTE",
                    valueText = String.format("%02d", minute),
                    onMinus = { minute = (minute + 55) % 60 },
                    onPlus = { minute = (minute + 5) % 60 },
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "REPEAT DAYS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    WeekdayCode.entries.forEach { day ->
                        val active = day.name in selectedDays
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow)
                                .clickable {
                                    selectedDays = if (active) selectedDays - day.name else selectedDays + day.name
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = day.shortLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            SaveButton(
                label = if (initial.id.isBlank()) "Set Reminder" else "Save Reminder",
                enabled = title.isNotBlank() && !isSaving,
                onClick = {
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            note = note.trim(),
                            hour = hour.toLong(),
                            minute = minute.toLong(),
                            enabled = enabled,
                            repeatDays = selectedDays.toList().ifEmpty { WeekdayCode.ALL_NAMES }
                        )
                    )
                }
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreferencesEditorSheet(
    prefs: UserPrefs,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long, Long, Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var dailyGoal by remember(prefs) { mutableIntStateOf(prefs.dailyGoalHours.toInt()) }
    var startHour by remember(prefs) { mutableIntStateOf(prefs.dayStartHour.toInt()) }
    var endHour by remember(prefs) { mutableIntStateOf(prefs.dayEndHour.toInt()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SheetHeader(
                kicker = "SCHEDULE WINDOW",
                title = "Daily Preferences",
                showDelete = false,
                onDelete = {}
            )

            StepperField(
                label = "DAILY FOCUS GOAL",
                valueText = "$dailyGoal hrs",
                onMinus = { dailyGoal = (dailyGoal - 1).coerceAtLeast(1) },
                onPlus = { dailyGoal = (dailyGoal + 1).coerceAtMost(24) }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StepperField(
                    label = "FIRST HOUR",
                    valueText = DateKeys.formatHourLabel(startHour),
                    onMinus = { startHour = (startHour - 1).coerceAtLeast(0) },
                    onPlus = { startHour = (startHour + 1).coerceAtMost(12) },
                    modifier = Modifier.weight(1f)
                )
                StepperField(
                    label = "LAST HOUR",
                    valueText = DateKeys.formatHourLabel(endHour),
                    onMinus = { endHour = (endHour - 1).coerceAtLeast(13) },
                    onPlus = { endHour = (endHour + 1).coerceAtMost(23) },
                    modifier = Modifier.weight(1f)
                )
            }

            SaveButton(
                label = "Save Preferences",
                enabled = !isSaving,
                onClick = { onSave(dailyGoal.toLong(), startHour.toLong(), endHour.toLong()) }
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SheetHeader(
    kicker: String,
    title: String,
    showDelete: Boolean,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = kicker,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                letterSpacing = 1.5.sp
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (showDelete) {
            IconButton(onClick = onDelete, modifier = Modifier.testTag("sheet_delete_button")) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun StepperField(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, top = 2.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onMinus) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = "Decrease $label",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onPlus) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Increase $label",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("sheet_save_button")
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp)
        )
    }
}
