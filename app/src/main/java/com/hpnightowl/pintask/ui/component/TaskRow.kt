package com.hpnightowl.pintask.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hpnightowl.pintask.R
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.Urgency
import com.hpnightowl.pintask.data.model.dueLabel
import com.hpnightowl.pintask.data.model.repeatLabel
import com.hpnightowl.pintask.data.model.urgency

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskRow(
    task: Task,
    index: Int,
    totalCount: Int,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onEditDue: () -> Unit,
    onEditRepeat: () -> Unit,
    onCyclePriority: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = if (task.isDone) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.outline
                },
                modifier = Modifier.size(8.dp)
            ) {}
            Spacer(Modifier.width(12.dp))
            Text(
                text = task.text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (task.isDone) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onMoveUp,
                    modifier = Modifier.size(28.dp),
                    enabled = index > 0
                ) {
                    Icon(
                        painterResource(R.drawable.ic_arrow_up),
                        stringResource(R.string.task_move_up),
                        Modifier.size(14.dp),
                        tint = if (index > 0) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        }
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    modifier = Modifier.size(28.dp),
                    enabled = index < totalCount - 1
                ) {
                    Icon(
                        painterResource(R.drawable.ic_arrow_down),
                        stringResource(R.string.task_move_down),
                        Modifier.size(14.dp),
                        tint = if (index < totalCount - 1) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        }
                    )
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    stringResource(R.string.task_remove),
                    Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                )
            }
        }

        // Wraps: a long weekday summary overflows one line on narrow screens.
        FlowRow(
            Modifier.padding(start = 20.dp, top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val overdue = task.urgency() == Urgency.OVERDUE
            MetaChip(
                icon = R.drawable.ic_calendar,
                text = task.dueLabel()?.let { stringResource(R.string.home_due, it) }
                    ?: stringResource(R.string.task_set_due),
                tint = if (overdue) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                onClick = onEditDue
            )
            val repeat = task.repeatLabel()
            MetaChip(
                icon = R.drawable.ic_repeat,
                text = repeat ?: stringResource(R.string.task_no_repeat),
                tint = if (repeat != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                onClick = onEditRepeat
            )
            MetaChip(
                icon = null,
                text = task
                    .priorityOrDefault()
                    .name
                    .lowercase()
                    .replaceFirstChar { it.uppercase() },
                tint = MaterialTheme.colorScheme.primary,
                onClick = onCyclePriority
            )
        }
    }
}

@Composable
private fun MetaChip(icon: Int?, text: String, tint: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) Icon(painterResource(icon), null, Modifier.size(14.dp), tint = tint)
            Text(text, style = MaterialTheme.typography.labelMedium, color = tint)
        }
    }
}
