package com.hpnightowl.pintask.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.TaskList
import com.hpnightowl.pintask.notification.PinNotificationManager
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = app.appContainer.taskRepository

    @SuppressLint("StaticFieldLeak")
    private val context = app.applicationContext

    /**
     * Null until DataStore emits. An empty list as the initial value made Home flash
     * "No lists yet" on every cold start, which reads as data loss.
     */
    val lists: StateFlow<ImmutableList<TaskList>?> = repository.lists.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        null
    )

    fun toggleTask(list: TaskList, taskId: String) = viewModelScope.launch {
        repository.toggleTask(list.id, taskId)
        if (list.isPinned) {
            repository
                .getList(list.id)
                ?.let { PinNotificationManager.updateList(context, it) }
        }
    }

    fun deleteList(list: TaskList) = viewModelScope.launch {
        if (list.isPinned) PinNotificationManager.unpinList(context, list.id)
        repository.deleteList(list.id)
    }

    fun togglePin(list: TaskList) = viewModelScope.launch {
        val pinned = !list.isPinned
        repository.setPinned(list.id, pinned)
        if (pinned) {
            PinNotificationManager.pinList(
                context,
                list.copy(isPinned = true, notificationPage = 0)
            )
        } else {
            PinNotificationManager.unpinList(context, list.id)
        }
    }

    fun addTask(list: TaskList, text: String) = viewModelScope.launch {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@launch
        repository.addTask(list.id, Task(id = UUID.randomUUID().toString(), text = trimmed))
        refreshNotification(list.id)
    }

    /** Hands back the deleted task and its position so the caller can offer an undo. */
    fun deleteTask(list: TaskList, task: Task, onDeleted: (Task, Int) -> Unit) = viewModelScope.launch {
        val index = repository.deleteTask(list.id, task.id) ?: return@launch
        refreshNotification(list.id)
        onDeleted(task, index)
    }

    fun restoreTask(listId: String, task: Task, index: Int) = viewModelScope.launch {
        repository.restoreTask(listId, task, index)
        refreshNotification(listId)
    }

    private suspend fun refreshNotification(listId: String) {
        repository.getList(listId)?.let { PinNotificationManager.updateList(context, it) }
    }
}
