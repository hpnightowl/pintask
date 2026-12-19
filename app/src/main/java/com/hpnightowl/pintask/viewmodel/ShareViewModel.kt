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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class ShareUiState(val lists: ImmutableList<TaskList>, val lastListId: String?) {
    /** Last list shared to, then the first pinned list, then the first list. */
    val defaultListId: String?
        get() = lastListId?.takeIf { id -> lists.any { it.id == id } }
            ?: lists.firstOrNull { it.isPinned }?.id
            ?: lists.firstOrNull()?.id
}

class ShareViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = app.appContainer.taskRepository
    private val applicationScope = app.appContainer.applicationScope

    @SuppressLint("StaticFieldLeak")
    private val context = app.applicationContext

    /** Null until DataStore emits, so the sheet never flashes "no lists" for users who have some. */
    val uiState: StateFlow<ShareUiState?> =
        combine(repository.lists, repository.lastShareListId, ::ShareUiState).stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            null
        )

    /**
     * Runs on the application scope: the activity finishes as soon as Add is tapped, and the
     * write and notification refresh must outlive it.
     */
    fun add(listId: String, text: String) = applicationScope.launch {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@launch
        repository.addTask(listId, Task(id = UUID.randomUUID().toString(), text = trimmed))
        repository.setLastShareListId(listId)
        repository.getList(listId)?.let { PinNotificationManager.updateList(context, it) }
    }

    /** For a first share before any list exists. */
    fun addToNewList(listName: String, text: String) = applicationScope.launch {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@launch
        val list = TaskList(
            id = UUID.randomUUID().toString(),
            name = listName,
            tasks = persistentListOf(Task(id = UUID.randomUUID().toString(), text = trimmed))
        )
        repository.saveList(list)
        repository.setLastShareListId(list.id)
    }
}
