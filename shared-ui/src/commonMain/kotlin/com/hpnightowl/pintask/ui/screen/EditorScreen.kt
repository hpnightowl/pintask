package com.hpnightowl.pintask.ui.screen

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hpnightowl.pintask.data.model.Priority
import com.hpnightowl.pintask.data.model.RepeatDays
import com.hpnightowl.pintask.data.model.RepeatMode
import com.hpnightowl.pintask.data.model.repeatMode
import com.hpnightowl.pintask.data.model.toDueDisplay
import com.hpnightowl.pintask.ui.LocalAppServices
import com.hpnightowl.pintask.ui.component.RepeatDialog
import com.hpnightowl.pintask.ui.component.RepeatPicker
import com.hpnightowl.pintask.ui.component.TaskRow
import com.hpnightowl.pintask.ui.resources.Res
import com.hpnightowl.pintask.ui.resources.action_cancel
import com.hpnightowl.pintask.ui.resources.default_labels
import com.hpnightowl.pintask.ui.resources.editor_add
import com.hpnightowl.pintask.ui.resources.editor_add_label
import com.hpnightowl.pintask.ui.resources.editor_change
import com.hpnightowl.pintask.ui.resources.editor_clear
import com.hpnightowl.pintask.ui.resources.editor_close
import com.hpnightowl.pintask.ui.resources.editor_discard
import com.hpnightowl.pintask.ui.resources.editor_discard_message
import com.hpnightowl.pintask.ui.resources.editor_discard_title
import com.hpnightowl.pintask.ui.resources.editor_due_date
import com.hpnightowl.pintask.ui.resources.editor_due_none
import com.hpnightowl.pintask.ui.resources.editor_keep_editing
import com.hpnightowl.pintask.ui.resources.editor_label_name
import com.hpnightowl.pintask.ui.resources.editor_list_name
import com.hpnightowl.pintask.ui.resources.editor_new_label
import com.hpnightowl.pintask.ui.resources.editor_priority
import com.hpnightowl.pintask.ui.resources.editor_quick_list
import com.hpnightowl.pintask.ui.resources.editor_quick_list_desc
import com.hpnightowl.pintask.ui.resources.editor_repeat
import com.hpnightowl.pintask.ui.resources.editor_repeat_desc
import com.hpnightowl.pintask.ui.resources.editor_save
import com.hpnightowl.pintask.ui.resources.editor_set
import com.hpnightowl.pintask.ui.resources.editor_suggested_labels
import com.hpnightowl.pintask.ui.resources.editor_task_hint
import com.hpnightowl.pintask.ui.resources.editor_task_name
import com.hpnightowl.pintask.ui.resources.editor_title_edit
import com.hpnightowl.pintask.ui.resources.editor_title_new
import com.hpnightowl.pintask.ui.resources.ic_add
import com.hpnightowl.pintask.ui.resources.ic_bolt
import com.hpnightowl.pintask.ui.resources.ic_calendar
import com.hpnightowl.pintask.ui.resources.ic_check
import com.hpnightowl.pintask.ui.resources.ic_close
import com.hpnightowl.pintask.viewmodel.EditorViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(listId: String?, onNavigateBack: () -> Unit) {
    // Held as a local rather than a parameter: a ViewModel is inherently unstable, and as a
    // parameter that would propagate into every caller's signature.
    val services = LocalAppServices.current
    val viewModel: EditorViewModel = viewModel {
        EditorViewModel(services.taskRepository, services.pinnedLists, services.applicationScope)
    }
    LaunchedEffect(listId) { viewModel.loadList(listId) }

    var taskInput by remember { mutableStateOf("") }
    var selectedPrio by remember { mutableStateOf(Priority.MEDIUM) }
    var selectedLabel by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf<Long?>(null) }
    var repeatMode by remember { mutableStateOf(RepeatMode.NONE) }
    var repeatDays by remember { mutableIntStateOf(RepeatDays.NONE) }
    var showDatePicker by remember { mutableStateOf(false) }
    var dueEditIndex by remember { mutableStateOf<Int?>(null) }
    var repeatEditIndex by remember { mutableStateOf<Int?>(null) }
    var showAddLabel by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current

    val customLabels by viewModel.customLabels.collectAsStateWithLifecycle()
    val labels = (stringArrayResource(Res.array.default_labels).toList() + customLabels)
        .distinct().toImmutableList()

    fun submit() {
        val t = taskInput.trim()
        if (t.isNotEmpty()) {
            viewModel.addTask(t, selectedPrio, selectedLabel, dueDate, repeatMode, repeatDays)
            taskInput = ""
            dueDate = null
            // Priority, label and repeat stay put: consecutive tasks usually share them.
        }
        keyboard?.hide()
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dueDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dueDate = state.selectedDateMillis
                    showDatePicker = false
                }) { Text(stringResource(Res.string.editor_set)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDatePicker = false
                }) { Text(stringResource(Res.string.action_cancel)) }
            }
        ) { DatePicker(state = state) }
    }

    dueEditIndex?.let { idx ->
        val current = viewModel.tasks.getOrNull(idx)?.dueDate
        val state = rememberDatePickerState(initialSelectedDateMillis = current)
        DatePickerDialog(onDismissRequest = { dueEditIndex = null }, confirmButton = {
            TextButton(onClick = {
                viewModel.setTaskDue(
                    idx,
                    state.selectedDateMillis
                )
                dueEditIndex = null
            }) {
                Text(stringResource(Res.string.editor_set))
            }
        }, dismissButton = {
            Row {
                TextButton(onClick = {
                    viewModel.setTaskDue(idx, null)
                    dueEditIndex = null
                }) { Text(stringResource(Res.string.editor_clear)) }
                TextButton(onClick = { dueEditIndex = null }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            }
        }) { DatePicker(state = state) }
    }

    repeatEditIndex?.let { idx ->
        val task = viewModel.tasks.getOrNull(idx)
        if (task == null) {
            repeatEditIndex = null
        } else {
            RepeatDialog(
                taskText = task.text,
                initialMode = task.repeatMode(),
                initialDays = task.repeatDays,
                onConfirm = { mode, days ->
                    viewModel.setTaskRepeat(idx, mode, days)
                    repeatEditIndex = null
                },
                onDismiss = { repeatEditIndex = null }
            )
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(Res.string.editor_discard_title)) },
            text = { Text(stringResource(Res.string.editor_discard_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    onNavigateBack()
                }) {
                    Text(stringResource(Res.string.editor_discard))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(stringResource(Res.string.editor_keep_editing))
                }
            }
        )
    }

    if (showAddLabel) {
        var newLabel by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddLabel = false },
            title = { Text(stringResource(Res.string.editor_new_label)) },
            text = {
                OutlinedTextField(
                    value = newLabel,
                    onValueChange = { if (it.length <= 20) newLabel = it },
                    singleLine = true,
                    label = { Text(stringResource(Res.string.editor_label_name)) }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = newLabel.trim()
                    if (trimmed.isNotEmpty()) {
                        viewModel.saveCustomLabel(trimmed)
                        selectedLabel = trimmed
                    }
                    showAddLabel = false
                }) { Text(stringResource(Res.string.editor_add)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddLabel = false }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (listId == null) Res.string.editor_title_new else Res.string.editor_title_edit
                        ),
                        fontFamily = com.hpnightowl.pintask.ui.theme.HankenGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        // Tasks added here are only in memory until Save, so leaving would throw
                        // them away — and nothing would reach the phone's storage or the watch.
                        if (viewModel.hasUnsavedChanges()) confirmDiscard = true else onNavigateBack()
                    }) {
                        Icon(
                            painterResource(Res.drawable.ic_close),
                            stringResource(Res.string.editor_close),
                            Modifier.size(22.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Button(
                    onClick = {
                        viewModel.save()
                        onNavigateBack()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(painterResource(Res.drawable.ic_check), null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(Res.string.editor_save),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                OutlinedTextField(
                    value = viewModel.listName.value,
                    onValueChange = { viewModel.listName.value = it },
                    label = { Text(stringResource(Res.string.editor_list_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            item {
                FieldLabel(stringResource(Res.string.editor_task_name))
                OutlinedTextField(
                    value = taskInput,
                    onValueChange = { if (it.length <= 40) taskInput = it },
                    placeholder = { Text(stringResource(Res.string.editor_task_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    trailingIcon = {
                        if (taskInput.isNotEmpty()) {
                            IconButton(onClick = { submit() }) {
                                Icon(
                                    painterResource(Res.drawable.ic_add),
                                    stringResource(Res.string.editor_add),
                                    Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                )
            }

            item {
                SettingCard {
                    Icon(
                        painterResource(Res.drawable.ic_calendar),
                        null,
                        Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.editor_due_date),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            dueDate?.toDueDisplay() ?: stringResource(Res.string.editor_due_none),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { showDatePicker = true }) {
                        Text(
                            stringResource(
                                if (dueDate == null) Res.string.editor_set else Res.string.editor_change
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                SettingCard {
                    Icon(
                        painterResource(Res.drawable.ic_bolt),
                        null,
                        Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.editor_quick_list),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            stringResource(Res.string.editor_quick_list_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = viewModel.isQuickList.value,
                        onCheckedChange = { viewModel.isQuickList.value = it }
                    )
                }
            }

            item {
                FieldLabel(stringResource(Res.string.editor_repeat))
                RepeatPicker(
                    mode = repeatMode,
                    days = repeatDays,
                    onModeChange = { repeatMode = it },
                    onDaysChange = { repeatDays = it }
                )
                if (repeatMode != RepeatMode.NONE) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(Res.string.editor_repeat_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                FieldLabel(stringResource(Res.string.editor_priority))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Priority.entries.forEach { p ->
                        PriorityButton(p, selectedPrio == p, Modifier.weight(1f)) {
                            selectedPrio = p
                        }
                    }
                }
            }

            item {
                FieldLabel(stringResource(Res.string.editor_suggested_labels))
                FlowRowLabels(
                    labels,
                    selectedLabel,
                    onSelect = { selectedLabel = if (selectedLabel == it) "" else it },
                    onAdd = { showAddLabel = true }
                )
            }

            if (viewModel.tasks.isNotEmpty()) {
                item {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${viewModel.tasks.size} tasks",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                itemsIndexed(viewModel.tasks, key = { _, t -> t.id }) { index, task ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TaskRow(
                            task = task,
                            index = index,
                            totalCount = viewModel.tasks.size,
                            onMoveUp = { viewModel.moveTaskUp(index) },
                            onMoveDown = { viewModel.moveTaskDown(index) },
                            onDelete = { viewModel.removeTask(task) },
                            onEditDue = { dueEditIndex = index },
                            onEditRepeat = { repeatEditIndex = index },
                            onCyclePriority = { viewModel.cycleTaskPriority(index) },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        letterSpacing = 1.5.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
private fun SettingCard(content: @Composable RowScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
private fun PriorityButton(priority: Priority, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val border =
        if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, border),
        modifier = modifier
            .height(72.dp)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                priority.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowLabels(
    labels: ImmutableList<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEach { label ->
            val isSel = selected == label
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isSel) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.clickable { onSelect(label) }
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isSel) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .clickable { onAdd() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(Res.drawable.ic_add),
                stringResource(Res.string.editor_add_label),
                Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
