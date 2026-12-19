package com.hpnightowl.pintask.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hpnightowl.pintask.data.model.Priority
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.TaskList
import com.hpnightowl.pintask.data.model.Urgency
import com.hpnightowl.pintask.data.model.dueLabel
import com.hpnightowl.pintask.data.model.rank
import com.hpnightowl.pintask.data.model.repeatLabel
import com.hpnightowl.pintask.data.model.urgency
import com.hpnightowl.pintask.ui.LocalAppServices
import com.hpnightowl.pintask.ui.resources.Res
import com.hpnightowl.pintask.ui.resources.action_cancel
import com.hpnightowl.pintask.ui.resources.home_add_task
import com.hpnightowl.pintask.ui.resources.home_delete
import com.hpnightowl.pintask.ui.resources.home_delete_list
import com.hpnightowl.pintask.ui.resources.home_delete_list_message
import com.hpnightowl.pintask.ui.resources.home_delete_list_title
import com.hpnightowl.pintask.ui.resources.home_due
import com.hpnightowl.pintask.ui.resources.home_empty_subtitle
import com.hpnightowl.pintask.ui.resources.home_empty_title
import com.hpnightowl.pintask.ui.resources.home_more_tasks
import com.hpnightowl.pintask.ui.resources.home_new_list
import com.hpnightowl.pintask.ui.resources.home_new_task
import com.hpnightowl.pintask.ui.resources.home_no_tasks
import com.hpnightowl.pintask.ui.resources.home_pin
import com.hpnightowl.pintask.ui.resources.home_remove_task
import com.hpnightowl.pintask.ui.resources.home_search
import com.hpnightowl.pintask.ui.resources.home_search_clear
import com.hpnightowl.pintask.ui.resources.home_search_empty
import com.hpnightowl.pintask.ui.resources.home_search_hint
import com.hpnightowl.pintask.ui.resources.home_section_all
import com.hpnightowl.pintask.ui.resources.home_section_pinned
import com.hpnightowl.pintask.ui.resources.home_show_less
import com.hpnightowl.pintask.ui.resources.home_task_deleted
import com.hpnightowl.pintask.ui.resources.home_title
import com.hpnightowl.pintask.ui.resources.home_undo
import com.hpnightowl.pintask.ui.resources.home_unpin
import com.hpnightowl.pintask.ui.resources.ic_add
import com.hpnightowl.pintask.ui.resources.ic_arrow_down
import com.hpnightowl.pintask.ui.resources.ic_arrow_up
import com.hpnightowl.pintask.ui.resources.ic_check
import com.hpnightowl.pintask.ui.resources.ic_close
import com.hpnightowl.pintask.ui.resources.ic_delete
import com.hpnightowl.pintask.ui.resources.ic_list
import com.hpnightowl.pintask.ui.resources.ic_pin_filled
import com.hpnightowl.pintask.ui.resources.ic_pin_outline
import com.hpnightowl.pintask.ui.resources.ic_search
import com.hpnightowl.pintask.ui.resources.ic_settings
import com.hpnightowl.pintask.ui.resources.priority_high
import com.hpnightowl.pintask.ui.resources.priority_low
import com.hpnightowl.pintask.ui.resources.priority_medium
import com.hpnightowl.pintask.ui.resources.settings_title
import com.hpnightowl.pintask.viewmodel.HomeViewModel
import com.hpnightowl.pintask.viewmodel.WaterToday
import com.hpnightowl.pintask.viewmodel.WaterViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun HomeRoute(onNavigateToEditor: (String?) -> Unit, onNavigateToSettings: () -> Unit, onNavigateToWater: () -> Unit,) {
    val services = LocalAppServices.current
    val viewModel: HomeViewModel = viewModel {
        HomeViewModel(services.taskRepository, services.pinnedLists)
    }
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val waterViewModel: WaterViewModel = viewModel { WaterViewModel(services.waterRepository) }
    val water by waterViewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    HomeScreen(
        lists = lists ?: persistentListOf(),
        // Suppresses the empty state until the first emission, so a cold start does not
        // flash "No lists yet" over data that is about to arrive.
        loaded = lists != null,
        snackbarHostState = snackbarHostState,
        onNavigateToEditor = onNavigateToEditor,
        onNavigateToSettings = onNavigateToSettings,
        water = water?.takeIf { it.settings.showOnHome },
        onAddWater = { waterViewModel.addDrink() },
        onOpenWater = onNavigateToWater,
        onToggleTask = viewModel::toggleTask,
        onTogglePin = viewModel::togglePin,
        onDeleteList = viewModel::deleteList,
        onAddTask = viewModel::addTask,
        onDeleteTask = { list, task ->
            viewModel.deleteTask(list, task) { deleted, index ->
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = getString(Res.string.home_task_deleted, deleted.text),
                        actionLabel = getString(Res.string.home_undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restoreTask(list.id, deleted, index)
                    }
                }
            }
        }
    )
}

@Composable
fun HomeScreen(
    lists: ImmutableList<TaskList>,
    loaded: Boolean,
    snackbarHostState: SnackbarHostState,
    onNavigateToEditor: (String?) -> Unit,
    onNavigateToSettings: () -> Unit,
    water: WaterToday?,
    onAddWater: () -> Unit,
    onOpenWater: () -> Unit,
    onToggleTask: (TaskList, String) -> Unit,
    onTogglePin: (TaskList) -> Unit,
    onDeleteList: (TaskList) -> Unit,
    onAddTask: (TaskList, String) -> Unit,
    onDeleteTask: (TaskList, Task) -> Unit
) {
    var pendingDelete by remember { mutableStateOf<TaskList?>(null) }
    var searching by remember { mutableStateOf(false) }
    // Which list has its inline add-task field open, if any. Hoisted so the FAB can step
    // out of the way of the field, and so only one list can be in add mode at a time.
    var addingListId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }

    val q = query.trim().lowercase()
    val filtered = if (q.isEmpty()) {
        lists
    } else {
        lists.filter { list ->
            list.name.lowercase().contains(q) || list.tasks.any { it.text.lowercase().contains(q) }
        }
    }
    val pinned = filtered.filter { it.isPinned }
    val others = filtered.filter { !it.isPinned }
    val allTasks = lists.flatMap { it.tasks }
    val done = allTasks.count { it.isDone }
    val completionPct = if (allTasks.isEmpty()) 0 else done * 100 / allTasks.size

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(Res.string.home_delete_list_title)) },
            text = { Text(stringResource(Res.string.home_delete_list_message, target.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteList(target)
                    pendingDelete = null
                }) {
                    Text(
                        stringResource(Res.string.home_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDelete = null }
                ) { Text(stringResource(Res.string.action_cancel)) }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            // Hidden while an inline add-task field is open, where it would otherwise sit on
            // top of that field's confirm/cancel buttons.
            if (addingListId == null) {
                FloatingActionButton(
                    onClick = { onNavigateToEditor(null) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(
                        painterResource(Res.drawable.ic_add),
                        stringResource(Res.string.home_new_list),
                        Modifier.size(28.dp)
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val layoutDirection = LocalLayoutDirection.current
        LazyColumn(
            // imePadding() is required because enableEdgeToEdge() opts the window out of
            // adjustResize, so the Scaffold insets never grow when the keyboard opens and
            // the inline "add task" field would otherwise sit behind it.
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layoutDirection) + 20.dp,
                end = padding.calculateEndPadding(layoutDirection) + 20.dp,
                top = padding.calculateTopPadding() + 40.dp,
                bottom = padding.calculateBottomPadding() + 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(Res.string.home_title),
                        fontFamily = com.hpnightowl.pintask.ui.theme.HankenGrotesk,
                        fontWeight = FontWeight.Black,
                        fontSize = 52.sp,
                        letterSpacing = (-2).sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row {
                        IconButton(onClick = {
                            searching = !searching
                            if (!searching) query = ""
                        }) {
                            Icon(
                                painterResource(Res.drawable.ic_search),
                                stringResource(Res.string.home_search),
                                Modifier.size(24.dp),
                                tint = if (searching) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        IconButton(onClick = onNavigateToSettings) {
                            Icon(
                                painterResource(Res.drawable.ic_settings),
                                stringResource(Res.string.settings_title),
                                Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (searching) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(Res.string.home_search_hint)) },
                        leadingIcon = {
                            Icon(
                                painterResource(Res.drawable.ic_search),
                                null,
                                Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(
                                        painterResource(Res.drawable.ic_close),
                                        stringResource(Res.string.home_search_clear),
                                        Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (water != null && q.isEmpty()) {
                item(key = "water") { WaterCard(water, onAdd = onAddWater, onOpen = onOpenWater) }
            }

            if (filtered.isEmpty() && q.isNotEmpty()) {
                item {
                    Text(
                        stringResource(Res.string.home_search_empty, query),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            }

            if (pinned.isNotEmpty()) {
                item {
                    SectionHeader(
                        Res.drawable.ic_pin_filled,
                        stringResource(Res.string.home_section_pinned),
                        MaterialTheme.colorScheme.primary
                    )
                }
                items(pinned, key = { it.id }) { list ->
                    ListSection(
                        list = list,
                        onEdit = onNavigateToEditor,
                        onAddTask = onAddTask,
                        onTogglePin = onTogglePin,
                        onToggleTask = onToggleTask,
                        onDeleteList = { pendingDelete = list },
                        onDeleteTask = { task -> onDeleteTask(list, task) },
                        adding = addingListId == list.id,
                        onAddingChange = { addingListId = if (it) list.id else null }
                    )
                }
            }

            if (others.isNotEmpty()) {
                item {
                    SectionHeader(
                        Res.drawable.ic_list,
                        stringResource(Res.string.home_section_all),
                        MaterialTheme.colorScheme.onSurface
                    )
                }
                items(others, key = { it.id }) { list ->
                    ListSection(
                        list = list,
                        onEdit = onNavigateToEditor,
                        onAddTask = onAddTask,
                        onTogglePin = onTogglePin,
                        onToggleTask = onToggleTask,
                        onDeleteList = { pendingDelete = list },
                        onDeleteTask = { task -> onDeleteTask(list, task) },
                        adding = addingListId == list.id,
                        onAddingChange = { addingListId = if (it) list.id else null }
                    )
                }
            }

            if (loaded && lists.isEmpty()) {
                item { EmptyState() }
            }

            if (allTasks.isNotEmpty()) {
                item { PerformanceCard(completionPct, done, allTasks.size) }
            }
        }
    }
}

@Composable
private fun SectionHeader(icon: DrawableResource, label: String, tint: Color) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, Modifier.size(26.dp), tint = tint)
            Spacer(Modifier.width(10.dp))
            Text(
                label,
                fontFamily = com.hpnightowl.pintask.ui.theme.HankenGrotesk,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 28.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(thickness = 3.dp, color = tint.copy(alpha = 0.25f))
    }
}

private const val HOME_PREVIEW_TASKS = 5

/** Inner horizontal padding of a list card. */
private val CARD_PADDING = 16.dp

/** Where a task's text starts, so secondary labels line up under it. */
private val TASK_TEXT_INSET = CARD_PADDING + 26.dp + 14.dp

@Composable
private fun ListSection(
    list: TaskList,
    onEdit: (String?) -> Unit,
    onAddTask: (TaskList, String) -> Unit,
    onTogglePin: (TaskList) -> Unit,
    onToggleTask: (TaskList, String) -> Unit,
    onDeleteList: () -> Unit,
    onDeleteTask: (Task) -> Unit,
    adding: Boolean,
    onAddingChange: (Boolean) -> Unit
) {
    var expanded by remember(list.id) { mutableStateOf(false) }
    var newTask by remember(list.id) { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    fun submitNewTask() {
        val text = newTask.trim()
        if (text.isNotEmpty()) onAddTask(list, text)
        newTask = ""
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(vertical = 6.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onEdit(list.id) }
                    .padding(start = CARD_PADDING, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    list.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onTogglePin(list) }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        painterResource(
                            if (list.isPinned) Res.drawable.ic_pin_filled else Res.drawable.ic_pin_outline
                        ),
                        stringResource(if (list.isPinned) Res.string.home_unpin else Res.string.home_pin),
                        Modifier.size(18.dp),
                        tint = if (list.isPinned) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onDeleteList, modifier = Modifier.size(48.dp)) {
                    Icon(
                        painterResource(Res.drawable.ic_delete),
                        stringResource(Res.string.home_delete_list),
                        Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val sorted = remember(list.tasks) {
                list.tasks.sortedWith(compareBy({ it.isDone }, { it.urgency().rank() }))
            }
            val hidden = (sorted.size - HOME_PREVIEW_TASKS).coerceAtLeast(0)
            val visible = if (expanded) sorted else sorted.take(HOME_PREVIEW_TASKS)
            visible.forEach { task ->
                // Keyed so the swipe state belongs to the task, not to a row position.
                key(task.id) {
                    SwipeToDeleteRow(task = task, onDelete = { onDeleteTask(task) }) {
                        HomeTaskRow(task = task, onToggle = { onToggleTask(list, task.id) })
                    }
                }
            }
            if (list.tasks.isEmpty()) {
                Text(
                    stringResource(Res.string.home_no_tasks),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = TASK_TEXT_INSET, top = 4.dp, bottom = 8.dp)
                )
            } else if (hidden > 0) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(
                            start = TASK_TEXT_INSET,
                            end = CARD_PADDING,
                            top = 10.dp,
                            bottom = 10.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (expanded) {
                            stringResource(Res.string.home_show_less)
                        } else {
                            pluralStringResource(Res.plurals.home_more_tasks, hidden, hidden)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        painterResource(
                            if (expanded) Res.drawable.ic_arrow_up else Res.drawable.ic_arrow_down
                        ),
                        null,
                        Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (adding) {
                LaunchedEffect(list.id) { focusRequester.requestFocus() }
                OutlinedTextField(
                    value = newTask,
                    onValueChange = { if (it.length <= 40) newTask = it },
                    placeholder = { Text(stringResource(Res.string.home_new_task)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitNewTask() }),
                    trailingIcon = {
                        Row {
                            if (newTask.isNotBlank()) {
                                IconButton(onClick = { submitNewTask() }) {
                                    Icon(
                                        painterResource(Res.drawable.ic_check),
                                        stringResource(Res.string.home_add_task),
                                        Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(onClick = {
                                onAddingChange(false)
                                newTask = ""
                            }) {
                                Icon(
                                    painterResource(Res.drawable.ic_close),
                                    stringResource(Res.string.action_cancel),
                                    Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CARD_PADDING, vertical = 8.dp)
                        .focusRequester(focusRequester)
                )
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onAddingChange(true) }
                        .padding(horizontal = CARD_PADDING, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painterResource(Res.drawable.ic_add),
                        null,
                        Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(Res.string.home_add_task),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * Swipe-to-delete wrapper for a task row. Replaces the old per-row "x" button, which put an
 * unconfirmed destructive action under a 36dp target right beside the priority pill. Deletion
 * still routes through the undo snackbar in [HomeRoute].
 */
@Composable
private fun SwipeToDeleteRow(task: Task, onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = state,
        onDismiss = { onDelete() },
        backgroundContent = {
            val active = state.targetValue != SwipeToDismissBoxValue.Settled
            Row(
                Modifier
                    .fillMaxSize()
                    .background(
                        if (active) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            Color.Transparent
                        }
                    )
                    .padding(horizontal = CARD_PADDING),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (active) {
                    Icon(
                        painterResource(Res.drawable.ic_delete),
                        stringResource(Res.string.home_remove_task, task.text),
                        Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Icon(
                        painterResource(Res.drawable.ic_delete),
                        null,
                        Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        },
        content = { content() }
    )
}

/** Compact counterpart to the editor's ui.component.TaskRow. */
@Composable
private fun HomeTaskRow(task: Task, onToggle: () -> Unit) {
    val overdue = task.urgency() == Urgency.OVERDUE
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .toggleable(
                value = task.isDone,
                role = Role.Checkbox,
                onValueChange = { onToggle() }
            )
            .padding(horizontal = CARD_PADDING, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(7.dp))
                .then(
                    if (task.isDone) {
                        Modifier.background(MaterialTheme.colorScheme.primary)
                    } else {
                        Modifier.border(
                            2.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(7.dp)
                        )
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (task.isDone) {
                Icon(
                    painterResource(Res.drawable.ic_check),
                    null,
                    Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                task.text,
                fontFamily = com.hpnightowl.pintask.ui.theme.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = if (task.isDone) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textDecoration = if (task.isDone) TextDecoration.LineThrough else null
            )
            metadataFor(task)?.let { meta ->
                Text(
                    meta.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (overdue) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    }
                )
            }
        }
        // MEDIUM is Task's default, so pilling it put a badge on every untouched task and
        // drowned out the ones the user actually set. Only deliberate priorities show.
        val priority = task.priorityOrDefault()
        if (priority != Priority.MEDIUM && !task.isDone) {
            Spacer(Modifier.width(8.dp))
            PriorityPill(priority)
        }
    }
}

@Composable
private fun metadataFor(task: Task): String? = listOfNotNull(
    task.repeatLabel(),
    task.dueLabel()?.let { stringResource(Res.string.home_due, it) }
        ?: task.label.ifEmpty { null }
).ifEmpty { null }
    ?.joinToString(" · ")

@Composable
private fun PriorityPill(priority: Priority) {
    val (label, bg, fg) = when (priority) {
        Priority.HIGH -> Triple(
            stringResource(Res.string.priority_high),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )

        Priority.MEDIUM -> Triple(
            stringResource(Res.string.priority_medium),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )

        Priority.LOW -> Triple(
            stringResource(Res.string.priority_low),
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            color = fg,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painterResource(Res.drawable.ic_pin_filled),
            null,
            Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(Res.string.home_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(Res.string.home_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PerformanceCard(completionPct: Int, done: Int, total: Int) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(24.dp)) {
            Text(
                "PERFORMANCE",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "$completionPct%",
                fontFamily = com.hpnightowl.pintask.ui.theme.HankenGrotesk,
                fontWeight = FontWeight.Black,
                fontSize = 44.sp,
                letterSpacing = (-1).sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (completionPct >= 80) {
                    "You're ahead of your schedule. Keep going."
                } else {
                    "$done of $total tasks done."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
