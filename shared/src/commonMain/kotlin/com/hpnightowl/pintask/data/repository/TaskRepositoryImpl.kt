package com.hpnightowl.pintask.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.hpnightowl.pintask.data.model.AppData
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.TaskList
import com.hpnightowl.pintask.data.model.applyRollover
import com.hpnightowl.pintask.data.model.completed
import com.hpnightowl.pintask.data.model.pinnedPageCount
import com.hpnightowl.pintask.data.model.today
import com.hpnightowl.pintask.domain.repository.TaskRepository
import com.hpnightowl.pintask.domain.repository.TaskRepository.Companion.TASKS_PER_PAGE
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.time.Clock

private val APP_DATA_KEY = stringPreferencesKey("app_data")
private val THEME_KEY = stringPreferencesKey("theme_mode")
private val DYNAMIC_COLOR_KEY = booleanPreferencesKey("dynamic_color")
private val HOME_LAYOUT_V2_KEY = booleanPreferencesKey("home_layout_v2")
private val LAST_SHARE_LIST_KEY = stringPreferencesKey("last_share_list_id")

/**
 * Platform work that follows a write. Android pushes to the watch and reschedules reminders;
 * desktop has neither, so every callback defaults to doing nothing.
 */
interface TaskDataListener {
    /**
     * Runs on the sync scope, never under the write lock. Delivery is conflated: a burst of
     * writes delivers only the newest snapshot, which is all a mirror (like the watch) needs.
     */
    suspend fun onDataSnapshot(data: AppData) {}

    /** Runs inside the write, and only when a task's due date or done state changed. */
    suspend fun onReminderInputsChanged(data: AppData) {}
}

private fun now(): Long = Clock.System.now().toEpochMilliseconds()

/**
 * The single writer for all app data. Every platform hands in its own [dataStore]; the file
 * name on Android stays `pintask_data`, so data written by earlier versions is read unchanged.
 */
class TaskRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
    private val ioDispatcher: CoroutineDispatcher,
    syncScope: CoroutineScope,
    private val listener: TaskDataListener = object : TaskDataListener {},
) : TaskRepository {
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Snapshots are handed off here instead of being awaited inside [writeData]: the watch push
     * is a Play Services call with a 10s timeout, and awaiting it under [mutex] made an
     * unreachable watch stall every subsequent write. CONFLATED keeps a single ordered consumer
     * while collapsing bursts down to the newest snapshot.
     */
    private val snapshots = Channel<AppData>(Channel.CONFLATED)

    init {
        syncScope.launch {
            for (data in snapshots) {
                listener.onDataSnapshot(data)
            }
        }
    }

    private val appData: Flow<AppData> =
        dataStore.data.catch { emit(emptyPreferences()) }.map { prefs ->
            val raw = prefs[APP_DATA_KEY] ?: return@map AppData()
            runCatching { json.decodeFromString<AppData>(raw) }.getOrDefault(AppData())
        }

    override val lists: Flow<ImmutableList<TaskList>> = appData.map { it.lists }
    override val customLabels: Flow<ImmutableList<String>> = appData.map { it.customLabels }

    override val themeMode: Flow<String> =
        dataStore.data.catch { emit(emptyPreferences()) }.map { it[THEME_KEY] ?: "system" }

    override val dynamicColor: Flow<Boolean> =
        dataStore.data.catch { emit(emptyPreferences()) }
            .map { it[DYNAMIC_COLOR_KEY] ?: false }

    override val homeLayoutV2: Flow<Boolean> =
        dataStore.data.catch { emit(emptyPreferences()) }
            .map { it[HOME_LAYOUT_V2_KEY] ?: false }

    override val lastShareListId: Flow<String?> =
        dataStore.data.catch { emit(emptyPreferences()) }.map { it[LAST_SHARE_LIST_KEY] }

    // Decoding and encoding the whole task graph is not cheap, and callers reach this from
    // viewModelScope (Dispatchers.Main.immediate), so both sides move to [ioDispatcher].
    private suspend fun readData(): AppData = withContext(ioDispatcher) {
        runCatching {
            val raw = dataStore.data.first()[APP_DATA_KEY] ?: return@runCatching AppData()
            json.decodeFromString<AppData>(raw)
        }.getOrDefault(AppData())
    }

    private var lastReminderSignature: Int? = null

    private suspend fun writeData(data: AppData) = withContext(ioDispatcher) {
        dataStore.edit { it[APP_DATA_KEY] = json.encodeToString(data) }
        snapshots.trySend(data)

        // Rescheduling reminders costs one WorkManager transaction per due-dated task on Android,
        // so only notify when the reminder inputs actually change.
        val signature = reminderSignature(data)
        if (signature != lastReminderSignature) {
            lastReminderSignature = signature
            listener.onReminderInputsChanged(data)
        }
    }

    private fun reminderSignature(data: AppData): Int = data.lists.flatMap { it.tasks }
        .mapNotNull { task -> task.dueDate?.let { Triple(task.id, it, task.isDone) } }.hashCode()

    override suspend fun saveList(list: TaskList) = mutex.withLock {
        val data = readData()
        val lists = data.lists.toMutableList()
        val stamped = list.copy(lastModifiedAt = now())
        val idx = lists.indexOfFirst { it.id == list.id }
        if (idx >= 0) lists[idx] = stamped else lists.add(stamped)
        writeData(data.copy(lists = lists.toImmutableList()))
    }

    override suspend fun deleteList(id: String) = mutex.withLock {
        val data = readData()
        writeData(data.copy(lists = data.lists.filter { it.id != id }.toImmutableList()))
    }

    override suspend fun setPinned(listId: String, pinned: Boolean) = mutex.withLock {
        val data = readData()
        writeData(
            data.copy(
                lists = data.lists.map { list ->
                    if (list.id == listId) {
                        list.copy(
                            isPinned = pinned,
                            notificationPage = 0,
                            lastModifiedAt = now()
                        )
                    } else {
                        list
                    }
                }.toImmutableList()
            )
        )
    }

    override suspend fun toggleTask(listId: String, taskId: String) = mutex.withLock {
        val data = readData()
        val today = today()
        writeData(
            data.copy(
                lists = data.lists.map { list ->
                    if (list.id != listId) return@map list
                    list.copy(
                        lastModifiedAt = now(),
                        tasks = list.tasks.map { task ->
                            when {
                                task.id != taskId -> task
                                !task.isDone -> task.completed(today)
                                else -> task.copy(isDone = false)
                            }
                        }.toImmutableList()
                    )
                }.toImmutableList()
            )
        )
    }

    override suspend fun addTask(listId: String, task: Task) = mutex.withLock {
        val data = readData()
        if (data.lists.none { it.id == listId }) return@withLock
        writeData(
            data.copy(
                lists = data.lists.map { list ->
                    if (list.id != listId) {
                        list
                    } else {
                        list.copy(
                            tasks = (list.tasks + task).toImmutableList(),
                            lastModifiedAt = now()
                        )
                    }
                }.toImmutableList()
            )
        )
    }

    override suspend fun deleteTask(listId: String, taskId: String): Int? = mutex.withLock {
        val data = readData()
        val list = data.lists.find { it.id == listId } ?: return@withLock null
        val index = list.tasks.indexOfFirst { it.id == taskId }
        if (index < 0) return@withLock null
        val trimmed = list.copy(
            tasks = list.tasks.filterIndexed { i, _ -> i != index }.toImmutableList(),
            lastModifiedAt = now()
        )
        writeData(
            data.copy(
                lists = data.lists.map { if (it.id == listId) trimmed else it }
                    .toImmutableList()
            )
        )
        index
    }

    override suspend fun restoreTask(listId: String, task: Task, index: Int) = mutex.withLock {
        val data = readData()
        val list = data.lists.find { it.id == listId } ?: return@withLock
        if (list.tasks.any { it.id == task.id }) return@withLock
        val tasks = list.tasks.toMutableList()
        tasks.add(index.coerceIn(0, tasks.size), task)
        writeData(
            data.copy(
                lists = data.lists.map {
                    if (it.id == listId) {
                        it.copy(
                            tasks = tasks.toImmutableList(),
                            lastModifiedAt = now()
                        )
                    } else {
                        it
                    }
                }.toImmutableList()
            )
        )
    }

    override suspend fun applyRecurrenceRollover(): List<TaskList> = mutex.withLock {
        val data = readData()
        val rolled = data.applyRollover(today())
        if (rolled === data) return@withLock emptyList()
        writeData(rolled)
        val before = data.lists.associateBy { it.id }
        rolled.lists.filter { it.tasks != before[it.id]?.tasks }
    }

    override suspend fun advancePage(listId: String, delta: Int) = mutex.withLock {
        val data = readData()
        writeData(
            data.copy(
                lists = data.lists.map { list ->
                    if (list.id != listId) return@map list
                    val maxPage = list.pinnedPageCount(TASKS_PER_PAGE) - 1
                    list.copy(notificationPage = (list.notificationPage + delta).coerceIn(0, maxPage))
                }.toImmutableList()
            )
        )
    }

    override suspend fun getPinnedLists(): List<TaskList> = readData().lists.filter { it.isPinned }

    override suspend fun getList(id: String): TaskList? = readData().lists.find { it.id == id }

    override suspend fun setThemeMode(mode: String) {
        dataStore.edit { it[THEME_KEY] = mode }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[DYNAMIC_COLOR_KEY] = enabled }
    }

    override suspend fun setHomeLayoutV2(enabled: Boolean) {
        dataStore.edit { it[HOME_LAYOUT_V2_KEY] = enabled }
    }

    override suspend fun addCustomLabel(label: String) = mutex.withLock {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return@withLock
        val data = readData()
        if (data.customLabels.any { it.equals(trimmed, ignoreCase = true) }) return@withLock
        writeData(data.copy(customLabels = (data.customLabels + trimmed).toImmutableList()))
    }

    override suspend fun setLastShareListId(id: String) {
        dataStore.edit { it[LAST_SHARE_LIST_KEY] = id }
    }

    override suspend fun exportData(): AppData = readData()

    override suspend fun replaceData(data: AppData) = mutex.withLock {
        writeData(data)
    }
}
