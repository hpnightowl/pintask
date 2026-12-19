package com.hpnightowl.pintask.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hpnightowl.pintask.data.model.RepeatDays
import com.hpnightowl.pintask.data.model.RepeatMode
import com.hpnightowl.pintask.data.model.initial
import com.hpnightowl.pintask.ui.resources.Res
import com.hpnightowl.pintask.ui.resources.action_cancel
import com.hpnightowl.pintask.ui.resources.editor_repeat
import com.hpnightowl.pintask.ui.resources.repeat_all_days
import com.hpnightowl.pintask.ui.resources.repeat_daily
import com.hpnightowl.pintask.ui.resources.repeat_done
import com.hpnightowl.pintask.ui.resources.repeat_never
import com.hpnightowl.pintask.ui.resources.repeat_pick_a_day
import com.hpnightowl.pintask.ui.resources.repeat_weekdays
import com.hpnightowl.pintask.ui.resources.repeat_weekends
import com.hpnightowl.pintask.ui.resources.repeat_weekly
import kotlinx.datetime.DayOfWeek
import org.jetbrains.compose.resources.stringResource

@Composable
fun RepeatPicker(
    mode: RepeatMode,
    days: Int,
    onModeChange: (RepeatMode) -> Unit,
    onDaysChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModeChip(
                stringResource(Res.string.repeat_never),
                mode == RepeatMode.NONE,
                Modifier.weight(1f)
            ) {
                onModeChange(RepeatMode.NONE)
            }
            ModeChip(
                stringResource(Res.string.repeat_daily),
                mode == RepeatMode.DAILY,
                Modifier.weight(1f)
            ) {
                onModeChange(RepeatMode.DAILY)
            }
            ModeChip(
                stringResource(Res.string.repeat_weekly),
                mode == RepeatMode.WEEKLY,
                Modifier.weight(1f)
            ) {
                onModeChange(RepeatMode.WEEKLY)
                // Avoid landing on a rule with no occurrences.
                if (RepeatDays.selectedCount(days) == 0) onDaysChange(RepeatDays.WEEKDAYS)
            }
        }

        AnimatedVisibility(visible = mode == RepeatMode.WEEKLY) {
            Column {
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RepeatDays.ORDER.forEach { day ->
                        DayToggle(
                            day = day,
                            selected = RepeatDays.contains(days, day),
                            modifier = Modifier.weight(1f),
                            onClick = { onDaysChange(RepeatDays.toggle(days, day)) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PresetChip(
                        stringResource(Res.string.repeat_weekdays),
                        days == RepeatDays.WEEKDAYS
                    ) {
                        onDaysChange(RepeatDays.WEEKDAYS)
                    }
                    PresetChip(
                        stringResource(Res.string.repeat_weekends),
                        days == RepeatDays.WEEKENDS
                    ) {
                        onDaysChange(RepeatDays.WEEKENDS)
                    }
                    PresetChip(
                        stringResource(Res.string.repeat_all_days),
                        days == RepeatDays.EVERY_DAY
                    ) {
                        onDaysChange(RepeatDays.EVERY_DAY)
                    }
                }
                if (RepeatDays.selectedCount(days) == 0) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(Res.string.repeat_pick_a_day),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun RepeatDialog(
    taskText: String,
    initialMode: RepeatMode,
    initialDays: Int,
    onConfirm: (RepeatMode, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableStateOf(initialMode) }
    var days by remember { mutableIntStateOf(initialDays) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.editor_repeat)) },
        text = {
            Column {
                Text(
                    taskText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                RepeatPicker(
                    mode = mode,
                    days = days,
                    onModeChange = { mode = it },
                    onDaysChange = { days = it }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(mode, days) }) {
                Text(stringResource(Res.string.repeat_done))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        }
    )
}

@Composable
private fun ModeChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .height(48.dp)
            .clickable(role = Role.RadioButton, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun DayToggle(day: DayOfWeek, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = modifier
            .aspectRatio(1f)
            .clickable(role = Role.Checkbox, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                day.initial(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun PresetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
