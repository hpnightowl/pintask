package com.hpnightowl.pintask

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.hpnightowl.pintask.data.model.WaterData
import com.hpnightowl.pintask.data.repository.WaterRepositoryImpl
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

/** The water repository against a real DataStore file. */
class WaterRepositoryImplTest {
    private val dir: File = Files.createTempDirectory("pintask-water").toFile()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val day = 24 * 60 * 60_000L
    private var now = 100 * day
    private val changes = mutableListOf<WaterData>()

    private val repository = WaterRepositoryImpl(
        dataStore = PreferenceDataStoreFactory.createWithPath(
            scope = scope,
            produceFile = { File(dir, "pintask_data.preferences_pb").toOkioPath() }
        ),
        ioDispatcher = Dispatchers.IO,
        listener = { changes += it },
        clock = { now },
    )

    @AfterTest
    fun cleanUp() {
        scope.cancel()
        dir.deleteRecursively()
    }

    @Test
    fun drinksUseTheGlassSizeAndCanBeRemoved() = runBlocking {
        repository.updateSettings { it.copy(glassMl = 300) }
        repository.addDrink()
        repository.addDrink(ml = 500)

        val stored = repository.water.first()
        assertEquals(listOf(300, 500), stored.entries.map { it.ml })

        repository.removeEntry(stored.entries.first().id)
        assertEquals(listOf(500), repository.current().entries.map { it.ml })
        assertEquals(4, changes.size)
        assertEquals(repository.current(), changes.last())
    }

    @Test
    fun oldDaysArePrunedOnWrite() = runBlocking {
        repository.addDrink()
        now += 40 * day
        repository.addDrink()
        assertEquals(listOf(now), repository.current().entries.map { it.atMillis })
    }

    @Test
    fun quietUntilIsStored() = runBlocking {
        repository.setQuietUntil(now + 1000)
        assertEquals(now + 1000, repository.current().quietUntil)
    }
}
