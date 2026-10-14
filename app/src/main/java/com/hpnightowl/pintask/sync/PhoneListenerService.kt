package com.hpnightowl.pintask.sync

import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.notification.PinNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class PhoneListenerService : WearableListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    override fun onMessageReceived(event: MessageEvent) {
        if (event.data.size > MAX_PAYLOAD_BYTES) {
            Log.w(TAG, "Dropped oversized wear message on ${event.path}")
            return
        }
        when (event.path) {
            "/pintask/toggle" -> handleToggle(String(event.data))
        }
    }

    private fun handleToggle(payload: String) = launchGuarded {
        val obj = json.parseToJsonElement(payload).jsonObject
        val listId = obj["listId"]?.jsonPrimitive?.content ?: return@launchGuarded
        val taskId = obj["taskId"]?.jsonPrimitive?.content ?: return@launchGuarded
        val repo = appContainer.taskRepository
        repo.toggleTask(listId, taskId)
        val updated = repo.getList(listId) ?: return@launchGuarded
        if (updated.isPinned) PinNotificationManager.updateList(this@PhoneListenerService, updated)
    }

    // An uncaught throw from a malformed payload would kill the process; SupervisorJob
    // only stops siblings cancelling each other.
    private fun launchGuarded(block: suspend CoroutineScope.() -> Unit) = scope.launch {
        try {
            withTimeout(5_000L, block)
        } catch (e: Exception) {
            Log.w(TAG, "Dropped malformed or slow wear message", e)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "PhoneListenerService"

        const val MAX_PAYLOAD_BYTES = 8 * 1024
    }
}
