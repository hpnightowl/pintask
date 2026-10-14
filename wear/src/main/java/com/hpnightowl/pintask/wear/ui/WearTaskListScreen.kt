package com.hpnightowl.pintask.wear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.hpnightowl.pintask.wear.R
import com.hpnightowl.pintask.wear.data.WearAppData
import com.hpnightowl.pintask.wear.data.WearTask
import com.hpnightowl.pintask.wear.data.isOverdue
import com.hpnightowl.pintask.wear.sync.WearSyncRepository

private data class TaskEntry(val listId: String, val task: WearTask)

@Composable
fun WearTaskListScreen(
    data: WearAppData,
    connection: WearSyncRepository.Connection,
    syncing: Boolean,
    onToggleTask: (String, String) -> Unit,
    onSync: () -> Unit
) {
    val entries = data.lists
        .filter { it.isPinned }
        .flatMap { list -> list.tasks.map { TaskEntry(list.id, it) } }
        .sortedWith(compareBy({ it.task.isDone }, { !it.task.isOverdue() }))

    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = 28.dp, bottom = 56.dp, start = 8.dp, end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when {
            entries.isNotEmpty() -> {
                item { ListHeader { Text(stringResource(R.string.header_pinned)) } }
                items(entries, key = { it.task.id }) { entry ->
                    WearTaskRow(entry.task) { onToggleTask(entry.listId, entry.task.id) }
                }
            }

            // Nothing to show *and* no phone: say which, or a mismatched phone/watch build
            // reads as "the app is empty".
            connection == WearSyncRepository.Connection.NO_PHONE -> {
                item { ListHeader { Text(stringResource(R.string.app_name)) } }
                item {
                    EmptyMessage(
                        stringResource(R.string.not_connected),
                        stringResource(R.string.not_connected_hint)
                    )
                }
            }

            else -> {
                item { ListHeader { Text(stringResource(R.string.app_name)) } }
                item { EmptyMessage(stringResource(R.string.empty_no_pinned)) }
            }
        }

        // Wear OS reserves the downward swipe for the system shade and the rightward swipe for
        // dismiss, so a manual sync is a button rather than a pull gesture. The screen also
        // re-reads on every resume, so this is only needed to force a check on the spot.
        item {
            EdgeButton(onClick = onSync, enabled = !syncing) {
                Text(stringResource(if (syncing) R.string.syncing else R.string.sync_now))
            }
        }
    }
}

@Composable
private fun EmptyMessage(text: String, hint: String? = null) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (hint != null) {
            Text(
                hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun WearTaskRow(task: WearTask, onClick: () -> Unit) {
    val statusColor = when {
        task.isDone -> MaterialTheme.colorScheme.primary
        task.isOverdue() -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }
    val overdueLabel = stringResource(R.string.overdue)
    val secondary = task.label.ifEmpty { if (task.isOverdue()) overdueLabel else "" }
    Button(
        onClick = onClick,
        label = {
            Text(
                task.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (task.isDone) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        },
        secondaryLabel = if (secondary.isNotEmpty()) {
            { Text(secondary, style = MaterialTheme.typography.labelSmall, color = statusColor) }
        } else {
            null
        },
        icon = {
            Box(
                Modifier
                    .size(14.dp)
                    .background(statusColor, CircleShape)
            )
        },
        colors = ButtonDefaults.filledTonalButtonColors(),
        modifier = Modifier
    )
}
