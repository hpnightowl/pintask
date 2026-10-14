package com.hpnightowl.pintask.sync

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.hpnightowl.pintask.data.model.AppData
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json

/**
 * Pushes the phone's task data to the paired watch over the Play Services Data Layer.
 *
 * The Data Layer only delivers between a phone app and a watch app that share an application id
 * *and* a signing certificate. Mixing a release phone build with a debug watch build satisfies
 * neither and fails silently, which is why [push] reports a typed [Result] instead of swallowing
 * everything — a caller can then tell "no watch paired" apart from "the push actually failed".
 */
object WearSyncManager {
    private const val PATH_LISTS = "/pintask/lists"
    private const val KEY_JSON = "json"
    private const val TAG = "WearSyncManager"

    /** The Data Layer rejects DataItems above 100 KB. */
    private const val MAX_DATA_ITEM_BYTES = 100 * 1024

    /**
     * Bounds the Play Services call. Callers hold the repository write lock, so a hang here
     * would stall every subsequent task edit rather than just this sync.
     */
    private const val PUSH_TIMEOUT_MS = 10_000L

    private val json = Json { encodeDefaults = true }

    sealed interface Result {
        /** Handed to the Data Layer. The watch picks it up when it is in range. */
        data object Pushed : Result

        /**
         * Written and queued, but no watch is currently reachable. Not an error — the Data
         * Layer will replicate it when the watch reconnects.
         */
        data object NoWatch : Result

        /** Data exceeds the Data Layer's 100 KB item limit. */
        data object TooLarge : Result

        data class Failed(val cause: Throwable) : Result
    }

    suspend fun push(context: Context, data: AppData): Result {
        // customLabels are phone-only — the watch model has no field for them.
        val encoded = json.encodeToString(data.copy(customLabels = persistentListOf()))
        if (encoded.toByteArray().size > MAX_DATA_ITEM_BYTES) {
            Log.w(TAG, "Not syncing: payload exceeds the Data Layer's 100 KB item limit")
            return Result.TooLarge
        }

        val request = PutDataMapRequest.create(PATH_LISTS).apply {
            dataMap.putString(KEY_JSON, encoded)
            // Forces a TYPE_CHANGED event even when the task data itself is unchanged.
            dataMap.putLong("ts", System.currentTimeMillis())
        }

        // The DataItem is written unconditionally, even with no watch in range. DataItems are
        // persisted by Play Services and replicated whenever the watch reconnects, so writing
        // is what queues an offline change — skipping it would drop the update entirely.
        val written = runCatching {
            withTimeout(PUSH_TIMEOUT_MS) {
                Wearable.getDataClient(context).putDataItem(request.asPutDataRequest()).await()
            }
        }.onFailure { return Result.Failed(it) }

        // Node count is for reporting only, and is queried after the write so a slow or failing
        // NodeClient can never stop data being queued.
        val nodes = runCatching {
            Wearable.getNodeClient(context).connectedNodes.await()
        }.getOrDefault(emptyList())

        return if (nodes.isEmpty()) {
            Log.d(TAG, "Queued for a watch that is not currently connected")
            Result.NoWatch
        } else {
            Log.d(TAG, "Pushed to ${nodes.size} node(s): ${written.getOrNull()?.uri}")
            Result.Pushed
        }
    }
}
