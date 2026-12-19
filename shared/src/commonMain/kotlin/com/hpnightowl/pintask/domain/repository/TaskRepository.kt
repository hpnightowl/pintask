package com.hpnightowl.pintask.domain.repository

import com.hpnightowl.pintask.data.model.AppData
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.TaskList
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    val lists: Flow<ImmutableList<TaskList>>
    val themeMode: Flow<String>
    val dynamicColor: Flow<Boolean>

    /** Preview setting, Settings > Appearance: the big-percentage/day-strip Home layout. */
    val homeLayoutV2: Flow<Boolean>
    val customLabels: Flow<ImmutableList<String>>

    /** The list the share sheet last added to, so the next share defaults to it. */
    val lastShareListId: Flow<String?>

    suspend fun saveList(list: TaskList)

    suspend fun deleteList(id: String)

    suspend fun setPinned(listId: String, pinned: Boolean)

    suspend fun toggleTask(listId: String, taskId: String)

    suspend fun addTask(listId: String, task: Task)

    suspend fun deleteTask(listId: String, taskId: String): Int?

    suspend fun restoreTask(listId: String, task: Task, index: Int)

    suspend fun applyRecurrenceRollover(): List<TaskList>

    suspend fun advancePage(listId: String, delta: Int)

    suspend fun getPinnedLists(): List<TaskList>

    suspend fun getList(id: String): TaskList?

    suspend fun setThemeMode(mode: String)

    suspend fun setDynamicColor(enabled: Boolean)

    suspend fun setHomeLayoutV2(enabled: Boolean)

    suspend fun addCustomLabel(label: String)

    suspend fun setLastShareListId(id: String)

    suspend fun exportData(): AppData

    suspend fun replaceData(data: AppData)

    companion object {
        const val TASKS_PER_PAGE = 4
    }
}
