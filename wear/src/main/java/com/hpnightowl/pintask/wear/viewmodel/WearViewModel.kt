package com.hpnightowl.pintask.wear.viewmodel

import android.app.Application
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.wearable.Wearable
import com.hpnightowl.pintask.wear.R
import com.hpnightowl.pintask.wear.data.WearAppData
import com.hpnightowl.pintask.wear.sync.WearSyncRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json

class WearViewModel(app: Application) : AndroidViewModel(app) {
    private val sync = WearSyncRepository.getInstance(app)
    private val messageClient = Wearable.getMessageClient(app)
    private val json = Json { encodeDefaults = true }

    val appData: StateFlow<WearAppData> =
        sync.appData.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WearAppData())

    val connection: StateFlow<WearSyncRepository.Connection> = sync.connection.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        WearSyncRepository.Connection.UNKNOWN
    )

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    /** One-shot user-facing messages, as string resource ids. */
    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    init {
        refresh()
    }

    /** Silent re-read. Safe to call repeatedly; the activity calls it on every resume. */
    fun refresh() = viewModelScope.launch { sync.refresh() }

    /** Explicit user-triggered sync, which reports what happened. */
    fun syncNow() = viewModelScope.launch {
        if (_syncing.value) return@launch
        _syncing.value = true
        try {
            sync.refresh()
            showMessage(
                if (sync.connection.value == WearSyncRepository.Connection.CONNECTED) {
                    R.string.sync_done
                } else {
                    R.string.not_connected
                }
            )
        } finally {
            _syncing.value = false
        }
    }

    /**
     * Ticks the task on screen straight away, then asks the phone to make it real. Waiting for
     * the phone's round trip before redrawing makes the watch feel broken; if the message does
     * not land, the optimistic state is reverted so the UI never lies about what was saved.
     */
    fun toggleTask(listId: String, taskId: String) = viewModelScope.launch {
        val target = sync.isDone(taskId)?.not() ?: return@launch
        sync.setPendingToggle(taskId, target)

        val delivered = sendMessageToPhone(
            "/pintask/toggle",
            json.encodeToString(mapOf("listId" to listId, "taskId" to taskId))
        )
        if (!delivered) {
            sync.clearPendingToggle(taskId)
            showMessage(R.string.send_failed)
        }
    }

    private suspend fun showMessage(@StringRes resId: Int) {
        _messages.emit(resId)
    }

    /** True when the message reached at least one node. */
    private suspend fun sendMessageToPhone(path: String, payload: String): Boolean = runCatching {
        val nodes = Wearable.getNodeClient(getApplication<Application>()).connectedNodes.await()
        if (nodes.isEmpty()) {
            // MessageClient needs a live connection; unlike DataItems it does not queue.
            Log.w(TAG, "Dropping $path: no connected phone")
            return@runCatching false
        }
        nodes.forEach { node ->
            messageClient.sendMessage(node.id, path, payload.toByteArray()).await()
        }
        true
    }.getOrElse {
        // Silence here is what makes a mismatched phone/watch build so hard to diagnose.
        Log.w(TAG, "Failed to send $path to the phone", it)
        false
    }

    private companion object {
        const val TAG = "WearViewModel"
    }
}
