package com.hpnightowl.pintask.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.data.model.Priority
import com.hpnightowl.pintask.data.model.RepeatDays
import com.hpnightowl.pintask.data.model.RepeatMode
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.TaskList
import com.hpnightowl.pintask.data.model.toUtcMillis
import com.hpnightowl.pintask.data.model.today
import com.hpnightowl.pintask.notification.PinNotificationManager
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import java.util.UUID

class EditorViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = app.appContainer.taskRepository
    private val applicationScope = app.appContainer.applicationScope

    @SuppressLint("StaticFieldLeak")
    private val context = app.applicationContext

    var editingListId: String? = null
        private set

    val listName = mutableStateOf("")
    val isQuickList = mutableStateOf(false)

    // Carried from load to save so editing a list does not silently unpin it. Not UI state.
    private val isPinned = mutableStateOf(false)
    val tasks = mutableStateListOf<Task>()

    // The editor is a draft: tasks added here live in memory until save(), which is what
    // persists them and pushes to the watch. Closing without saving therefore discards work,
    // so the screen has to be able to ask first.
    private var baselineName = ""
    private var baselineTasks: List<Task> = emptyList()
    private var baselineQuickList = false

    fun hasUnsavedChanges(): Boolean = listName.value.trim() != baselineName ||
        isQuickList.value != baselineQuickList ||
        tasks.toList() != baselineTasks

    val customLabels: StateFlow<ImmutableList<String>> = repository.customLabels.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        persistentListOf()
    )

    fun loadList(id: String?) = viewModelScope.launch {
        editingListId = id
        if (id == null) {
            listName.value = ""
            isQuickList.value = false
            isPinned.value = false
            tasks.clear()
            markAsSaved()
            return@launch
        }
        val list = repository.getList(id) ?: return@launch
        listName.value = list.name
        isQuickList.value = list.isQuickList
        isPinned.value = list.isPinned
        tasks.clear()
        tasks.addAll(list.tasks)
        markAsSaved()
    }

    fun addTask(
        text: String,
        priority: Priority = Priority.MEDIUM,
        label: String = "",
        dueDate: Long? = null,
        repeat: RepeatMode = RepeatMode.NONE,
        repeatDays: Int = RepeatDays.NONE
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        tasks.add(
            Task(
                id = UUID.randomUUID().toString(),
                text = trimmed,
                priority = priority.name,
                label = label,
                dueDate = dueDate ?: startDateFor(repeat, repeatDays),
                repeat = repeat.name,
                repeatDays = repeatDays
            )
        )
    }

    private fun markAsSaved() {
        baselineName = listName.value.trim()
        baselineTasks = tasks.toList()
        baselineQuickList = isQuickList.value
    }

    /** Rollover needs a date to advance from, so repeating tasks always get one. */
    private fun startDateFor(repeat: RepeatMode, repeatDays: Int): Long? {
        val today = today()
        return when (repeat) {
            RepeatMode.NONE -> {
                null
            }

            RepeatMode.DAILY -> {
                today.toUtcMillis()
            }

            RepeatMode.WEEKLY -> {
                if (RepeatDays.selectedCount(repeatDays) == 0) return null
                val start = (0..7)
                    .asSequence()
                    .map { today.plus(it, DateTimeUnit.DAY) }
                    .first { RepeatDays.contains(repeatDays, it.dayOfWeek) }
                start.toUtcMillis()
            }
        }
    }

    fun setTaskRepeat(index: Int, repeat: RepeatMode, repeatDays: Int) {
        if (index !in tasks.indices) return
        val current = tasks[index]
        val days = if (repeat == RepeatMode.WEEKLY) repeatDays else RepeatDays.NONE
        tasks[index] = current.copy(
            repeat = repeat.name,
            repeatDays = days,
            dueDate = current.dueDate ?: startDateFor(repeat, days)
        )
    }

    fun setTaskDue(index: Int, dueDate: Long?) {
        if (index in tasks.indices) tasks[index] = tasks[index].copy(dueDate = dueDate)
    }

    fun cycleTaskPriority(index: Int) {
        if (index !in tasks.indices) return
        val next = when (tasks[index].priorityOrDefault()) {
            Priority.LOW -> Priority.MEDIUM
            Priority.MEDIUM -> Priority.HIGH
            Priority.HIGH -> Priority.LOW
        }
        tasks[index] = tasks[index].copy(priority = next.name)
    }

    fun removeTask(task: Task) = tasks.remove(task)

    fun moveTaskUp(index: Int) {
        if (index <= 0) return
        val tmp = tasks[index]
        tasks[index] = tasks[index - 1]
        tasks[index - 1] = tmp
    }

    fun moveTaskDown(index: Int) {
        if (index >= tasks.size - 1) return
        val tmp = tasks[index]
        tasks[index] = tasks[index + 1]
        tasks[index + 1] = tmp
    }

    fun saveCustomLabel(label: String) = viewModelScope.launch { repository.addCustomLabel(label) }

    fun save() = applicationScope.launch {
        val id = editingListId ?: UUID.randomUUID().toString().also { editingListId = it }
        val taskList = TaskList(
            id = id,
            name = listName.value.trim().ifEmpty { "My List" },
            tasks = tasks.toImmutableList(),
            isPinned = isPinned.value,
            isQuickList = isQuickList.value,
            lastModifiedAt = System.currentTimeMillis()
        )
        repository.saveList(taskList)
        markAsSaved()
        if (taskList.isPinned) {
            PinNotificationManager.updateList(context, taskList)
        } else {
            PinNotificationManager.unpinList(context, id)
        }
    }
}
