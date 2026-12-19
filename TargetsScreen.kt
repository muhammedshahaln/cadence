package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DateKeys
import com.example.data.GoalTarget
import com.example.data.TargetHorizon
import com.example.ui.components.EditorialSectionHeader
import com.example.ui.components.HairlineProgressBar
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.LuxurySegmentedSwitch
import com.example.ui.components.categoryAccentColor
import kotlin.math.roundToInt

@Composable
fun TargetsScreen(
    horizon: TargetHorizon,
    selectedWeekKey: String,
    selectedMonthKey: String,
    targets: List<GoalTarget>,
    onSelectHorizon: (TargetHorizon) -> Unit,
    onShiftWeek: (Int) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onAddTarget: (TargetHorizon) -> Unit,
    onEditTarget: (GoalTarget) -> Unit,
    onAdjustProgress: (GoalTarget, Long) -> Unit,
    onToggleComplete: (GoalTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePeriodKey = if (horizon == TargetHorizon.WEEKLY) selectedWeekKey else selectedMonthKey
    val periodLabel = if (horizon == TargetHorizon.WEEKLY) DateKeys.weekLabel(selectedWeekKey)
    else DateKeys.monthLabel(selectedMonthKey)

    val filtered = targets.filter { it.horizonEnum == horizon && it.periodKey == activePeriodKey }
    val avgProgress = if (filtered.isEmpty()) 0f else filtered.map { it.fraction }.average().toFloat()
    val doneCount = filtered.count { it.completed }
    val headerBg = MaterialTheme.colorScheme.surfaceContainerLowest

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            EditorialSectionHeader(
                kicker = "Intentional Horizons",
                title = "Main Targets"
            )
        }

        item {
            LuxurySegmentedSwitch(
                leftLabel = "Weekly",
                rightLabel = "Monthly",
                isRightSelected = horizon == TargetHorizon.MONTHLY,
                onSelectLeft = { onSelectHorizon(TargetHorizon.WEEKLY) },
                onSelectRight = { onSelectHorizon(TargetHorizon.MONTHLY) },
                modifier = Modifier.testTag("horizon_switch")
            )
        }

        // Featured Luxury Banner Card with subtle travertine artwork
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = headerBg,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_luxury_header),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(164.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(164.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to headerBg.copy(alpha = 0.86f),
                                    0.6f to headerBg.copy(alpha = 0.72f),
                                    1f to headerBg.copy(alpha = 0.90f)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    if (horizon == TargetHorizon.WEEKLY) onShiftWeek(-1) else onShiftMonth(-1)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                    contentDescription = "Previous period",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (horizon == TargetHorizon.WEEKLY) "WEEKLY FOCUS" else "MONTHLY ARC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    letterSpacing = 1.6.sp
                                )
                                Text(
                                    text = periodLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (horizon == TargetHorizon.WEEKLY) onShiftWeek(1) else onShiftMonth(1)
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = "Next period",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "${(avgProgress * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Average attainment",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "$doneCount / ${filtered.size}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Targets achieved",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        HairlineProgressBar(
                            progress = avgProgress,
                            height = 4.dp,
                            fillColor = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                LuxuryEmptyState(
                    icon = Icons.Outlined.Flag,
                    title = if (horizon == TargetHorizon.WEEKLY) "Anchor this week" else "Define this month",
                    subtitle = "Choose 1 to 3 decisive outcomes to guide every hour you plan.",
                    actionLabel = "Add ${horizon.label} Target",
                    onAction = { onAddTarget(horizon) }
                )
            }
        } else {
            items(filtered, key = { it.id }) { target ->
                TargetCard(
                    target = target,
                    onClick = { onEditTarget(target) },
                    onDecrement = { onAdjustProgress(target, -1L) },
                    onIncrement = { onAdjustProgress(target, 1L) },
                    onToggleComplete = { onToggleComplete(target) }
                )
            }
        }
    }
}

@Composable
private fun TargetCard(
    target: GoalTarget,
    onClick: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onToggleComplete: () -> Unit
) {
    val accent = categoryAccentColor(target.categoryEnum)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("target_card_${target.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (target.completed) MaterialTheme.colorScheme.tertiary else accent)
                    )
                    Text(
                        text = target.categoryEnum.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(onClick = onToggleComplete) {
                    Icon(
                        imageVector = if (target.completed) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (target.completed) "Mark incomplete" else "Mark target achieved",
                        tint = if (target.completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        textDecoration = if (target.completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (target.completed) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (target.description.isNotBlank()) {
                    Text(
                        text = target.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HairlineProgressBar(
                progress = target.fraction,
                height = 5.dp,
                fillColor = if (target.completed) MaterialTheme.colorScheme.tertiary else accent
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${target.progressCurrent} / ${target.progressGoal} ${target.unit}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "· ${(target.fraction * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDecrement) {
                        Icon(
                            imageVector = Icons.Outlined.Remove,
                            contentDescription = "Decrease progress",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    IconButton(onClick = onIncrement) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Increase progress",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
