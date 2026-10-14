package com.hpnightowl.pintask.wear.sync

import android.content.Context
import android.util.Log
import androidx.core.net.toUri
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.hpnightowl.pintask.wear.data.WearAppData
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json

/**
 * The watch's view of the phone's task data.
 *
 * The phone is the single source of truth: it owns storage, notifications and reminders, and it
 * publishes a full snapshot as a Data Layer item. The watch renders that snapshot and sends
 * intents back as messages.
 *
 * A round trip (message to phone → phone writes → phone publishes → watch receives) takes
 * long enough that a tap would otherwise appear to do nothing, so ticking a task applies
 * immediately as a *pending* override, dropped once the phone's snapshot confirms it.
 */
class WearSyncRepository private constructor(context: Context) {

    companion object {
        const val PATH_LISTS = "/pintask/lists"
        const val KEY_JSON = "json"
        private const val TAG = "WearSyncRepository"

        @Volatile
        private var INSTANCE: WearSyncRepository? = null

        fun getInstance(context: Context): WearSyncRepository = INSTANCE ?: synchronized(this) {
            INSTANCE ?: WearSyncRepository(context.applicationContext).also { INSTANCE = it }
        }
    }

    /**
     * Why the watch has nothing to show. "The phone has no pinned lists" and "the phone is
     * unreachable" look identical on screen otherwise, and that ambiguity is what makes a broken
     * pairing so hard to recognise.
     */
    enum class Connection { UNKNOWN, CONNECTED, NO_PHONE }

    private val dataClient: DataClient = Wearable.getDataClient(context)
    private val nodeClient = Wearable.getNodeClient(context)
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Exactly what the phone last published. */
    private val remoteSnapshot = MutableStateFlow(WearAppData())

    /** Task id → the done state this watch has requested but the phone has not yet confirmed. */
    private val pendingToggles = MutableStateFlow<PersistentMap<String, Boolean>>(persistentMapOf())

    /** The phone's snapshot with unconfirmed local taps applied. This is what the UI renders. */
    val appData: StateFlow<WearAppData> =
        combine(remoteSnapshot, pendingToggles) { remote, pending -> remote.withPending(pending) }
            .stateIn(scope, SharingStarted.Eagerly, WearAppData())

    private val _connection = MutableStateFlow(Connection.UNKNOWN)
    val connection: StateFlow<Connection> = _connection.asStateFlow()

    fun onDataChanged(events: DataEventBuffer) {
        events.forEach { event ->
            if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == PATH_LISTS) {
                val map = DataMapItem.fromDataItem(event.dataItem).dataMap
                if (applyRemoteSnapshot(map.getString(KEY_JSON))) {
                    _connection.value = Connection.CONNECTED
                }
            }
        }
    }

    /** Applies a tap locally so the UI responds now; [applyRemoteSnapshot] clears it later. */
    fun setPendingToggle(taskId: String, isDone: Boolean) {
        pendingToggles.update { it.put(taskId, isDone) }
    }

    /** Reverts an optimistic tap whose message never reached the phone. */
    fun clearPendingToggle(taskId: String) {
        pendingToggles.update { it.remove(taskId) }
    }

    fun isDone(taskId: String): Boolean? = appData.value.lists.firstNotNullOfOrNull { list ->
        list.tasks.firstOrNull { it.id == taskId }?.isDone
    }

    /**
     * Re-reads whatever the phone last published. Called on every resume, not only at startup: a
     * DataItem put while this app was not running is still there to be read.
     */
    suspend fun refresh() {
        _connection.value = runCatching {
            if (nodeClient.connectedNodes.await().isEmpty()) {
                Connection.NO_PHONE
            } else {
                Connection.CONNECTED
            }
        }.getOrElse {
            Log.w(TAG, "Could not query connected nodes", it)
            Connection.NO_PHONE
        }

        runCatching {
            val items = dataClient.getDataItems("wear://*$PATH_LISTS".toUri()).await()
            try {
                items.lastOrNull()?.let {
                    applyRemoteSnapshot(DataMapItem.fromDataItem(it).dataMap.getString(KEY_JSON))
                }
            } finally {
                // release() has to run even if decoding throws, or the buffer leaks.
                items.release()
            }
        }.onFailure { Log.w(TAG, "Could not read task data from the Data Layer", it) }
    }

    private fun applyRemoteSnapshot(raw: String?): Boolean {
        raw ?: return false
        val decoded = runCatching { json.decodeFromString<WearAppData>(raw) }
            .onFailure { Log.w(TAG, "Dropped malformed task data", it) }
            .getOrNull() ?: return false

        remoteSnapshot.value = decoded
        // Drop optimistic entries the phone has now confirmed. Anything still pending is a tap
        // the phone has not applied yet, so it keeps showing until it does.
        pendingToggles.update { pending ->
            if (pending.isEmpty()) return@update pending
            pending.mutate { draft ->
                decoded.lists.asSequence().flatMap { it.tasks.asSequence() }
                    .filter { draft[it.id] == it.isDone }
                    .forEach { draft.remove(it.id) }
            }
        }
        return true
    }
}

private fun WearAppData.withPending(pending: Map<String, Boolean>): WearAppData {
    if (pending.isEmpty()) return this
    return copy(
        lists = lists.map { list ->
            list.copy(
                tasks = list.tasks.map { task ->
                    pending[task.id]?.takeIf { it != task.isDone }?.let { task.copy(isDone = it) } ?: task
                }.toImmutableList()
            )
        }.toImmutableList()
    )
}
