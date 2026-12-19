package com.hpnightowl.pintask.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.hpnightowl.pintask.data.model.WaterData
import com.hpnightowl.pintask.data.model.WaterEntry
import com.hpnightowl.pintask.data.model.WaterRules
import com.hpnightowl.pintask.data.model.WaterSettings
import com.hpnightowl.pintask.data.model.newId
import com.hpnightowl.pintask.domain.repository.WaterRepository
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.time.Clock

private val WATER_KEY = stringPreferencesKey("water_data")

/** Platform work after every water change: reminder scheduling and the progress notification. */
fun interface WaterDataListener {
    suspend fun onWaterChanged(data: WaterData)
}

/**
 * Stores [WaterData] as JSON under its own key in the same DataStore file as the lists (DataStore
 * allows one instance per file, so the platform passes the shared one in).
 */
class WaterRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
    private val ioDispatcher: CoroutineDispatcher,
    private val listener: WaterDataListener = WaterDataListener {},
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : WaterRepository {
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun decode(raw: String?): WaterData =
        raw?.let { runCatching { json.decodeFromString<WaterData>(it) }.getOrNull() } ?: WaterData()

    override val water: Flow<WaterData> =
        dataStore.data.catch { emit(emptyPreferences()) }.map { decode(it[WATER_KEY]) }.distinctUntilChanged()

    override suspend fun current(): WaterData = withContext(ioDispatcher) {
        runCatching { decode(dataStore.data.first()[WATER_KEY]) }.getOrDefault(WaterData())
    }

    private suspend fun update(transform: (WaterData) -> WaterData) = mutex.withLock {
        val now = clock()
        val keepFrom = now - WaterRules.KEEP_DAYS * 24 * 60 * 60_000L
        val updated = transform(current()).let { data ->
            data.copy(entries = data.entries.filter { it.atMillis >= keepFrom }.toImmutableList())
        }
        withContext(ioDispatcher) { dataStore.edit { it[WATER_KEY] = json.encodeToString(updated) } }
        listener.onWaterChanged(updated)
    }

    override suspend fun addDrink(ml: Int?) = update { data ->
        val amount = ml ?: data.settings.glassMl
        data.copy(entries = (data.entries + WaterEntry(newId(), clock(), amount)).toImmutableList())
    }

    override suspend fun removeEntry(id: String) = update { data ->
        data.copy(entries = data.entries.filterNot { it.id == id }.toImmutableList())
    }

    override suspend fun updateSettings(transform: (WaterSettings) -> WaterSettings) = update { data ->
        data.copy(settings = transform(data.settings))
    }

    override suspend fun setQuietUntil(untilMillis: Long) = update { it.copy(quietUntil = untilMillis) }
}
