package com.hpnightowl.pintask

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.hpnightowl.pintask.data.model.AppData
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.TaskList
import com.hpnightowl.pintask.data.model.toUtcMillis
import com.hpnightowl.pintask.data.model.today
import com.hpnightowl.pintask.data.repository.TaskDataListener
import com.hpnightowl.pintask.data.repository.TaskRepositoryImpl
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Runs the shared repository against a real DataStore file, as the desktop app does. */
class TaskRepositoryImplTest {
    private val dir: File = Files.createTempDirectory("pintask-repo").toFile()
    private val file = File(dir, "pintask_data.preferences_pb")
    private val scopes = mutableListOf<CoroutineScope>()

    @AfterTest
    fun cleanUp() {
        scopes.forEach { it.cancel() }
        dir.deleteRecursively()
    }

    private fun repository(
        listener: TaskDataListener = object : TaskDataListener {},
        at: File = file
    ): TaskRepositoryImpl {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scopes += it }
        val dataStore = PreferenceDataStoreFactory.createWithPath(
            scope = scope,
            produceFile = { at.toOkioPath() }
        )
        return TaskRepositoryImpl(dataStore, Dispatchers.IO, scope, listener)
    }

    private val groceries = TaskList(
        id = "l1",
        name = "Groceries",
        tasks = persistentListOf(Task(id = "t1", text = "Milk"))
    )

    @Test
    fun savedListsSurviveARestart() = runBlocking {
        repository().saveList(groceries)

        // DataStore allows one open instance per file and releases it asynchronously after its
        // scope ends, so the "restarted" app reads a byte-for-byte copy of what was written.
        val copy = File(dir, "restarted.preferences_pb")
        file.copyTo(copy)
        val reopened = repository(at = copy)
        val lists = reopened.lists.first()
        assertEquals(listOf("Groceries"), lists.map { it.name })
        assertEquals(listOf("Milk"), lists.single().tasks.map { it.text })
    }

    @Test
    fun toggleAndDeleteUpdateTheStoredList() = runBlocking {
        val repo = repository()
        repo.saveList(groceries)
        repo.addTask("l1", Task(id = "t2", text = "Eggs"))
        repo.toggleTask("l1", "t1")

        val list = repo.getList("l1")!!
        assertEquals(listOf(true, false), list.tasks.map { it.isDone })

        assertEquals(1, repo.deleteTask("l1", "t2"))
        assertNull(repo.deleteTask("l1", "missing"))
        assertEquals(listOf("t1"), repo.getList("l1")!!.tasks.map { it.id })
    }

    @Test
    fun reminderHookRunsOnlyWhenDueDatesChange() = runBlocking {
        val calls = mutableListOf<AppData>()
        val repo = repository(
            object : TaskDataListener {
                override suspend fun onReminderInputsChanged(data: AppData) {
                    calls += data
                }
            }
        )
        repo.saveList(groceries)
        val afterFirstWrite = calls.size

        repo.setPinned("l1", true)
        assertEquals(afterFirstWrite, calls.size, "pinning does not touch reminders")

        repo.addTask("l1", Task(id = "t2", text = "Bread", dueDate = today().toUtcMillis()))
        assertEquals(afterFirstWrite + 1, calls.size)
        assertTrue(calls.last().lists.single().tasks.any { it.dueDate != null })
    }

    @Test
    fun preferencesAreStoredAlongsideTheData() = runBlocking {
        val repo = repository()
        assertEquals("system", repo.themeMode.first())
        repo.setThemeMode("dark")
        repo.setLastShareListId("l1")
        assertEquals("dark", repo.themeMode.first())
        assertEquals("l1", repo.lastShareListId.first())
    }
}
