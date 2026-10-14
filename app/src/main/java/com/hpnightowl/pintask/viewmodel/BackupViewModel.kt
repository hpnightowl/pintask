package com.hpnightowl.pintask.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.domain.repository.RestorePreview
import com.hpnightowl.pintask.sync.WearSyncManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BackupViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app.appContainer
    private val backup = container.backupRepository
    private val keys = container.recoveryKeyManager
    private val tasks = container.taskRepository

    val hasKey: StateFlow<Boolean> =
        keys.hasKey.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val autoSyncEnabled: StateFlow<Boolean> =
        backup.autoSyncEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val syncLocationName: StateFlow<String?> =
        backup.syncLocationName.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun enableAutoSync(destination: Uri, onDone: () -> Unit) = viewModelScope.launch {
        backup.enableAutoSync(destination)
        onDone()
    }

    fun disableAutoSync() = viewModelScope.launch { backup.disableAutoSync() }

    fun syncNow(onResult: (Result<Unit>) -> Unit) = viewModelScope.launch {
        onResult(backup.syncNow())
    }

    fun generateKey(onReady: (String) -> Unit) = viewModelScope.launch {
        onReady(keys.generateIfAbsent())
    }

    fun viewKey(onReady: (String?) -> Unit) = viewModelScope.launch {
        onReady(keys.getKey())
    }

    fun regenerateKey(onReady: (String) -> Unit) = viewModelScope.launch {
        onReady(keys.regenerate())
    }

    fun createBackup(destination: Uri, onResult: (Result<Unit>) -> Unit) = viewModelScope.launch {
        onResult(backup.createBackup(destination))
    }

    fun readBackup(source: Uri, recoveryKey: String, onResult: (Result<RestorePreview>) -> Unit) =
        viewModelScope.launch { onResult(backup.readBackup(source, recoveryKey)) }

    fun commitRestore(preview: RestorePreview, onDone: () -> Unit) = viewModelScope.launch {
        backup.commitRestore(preview)
        onDone()
    }

    /** Pushes current task data to the watch on demand, so a stuck sync is one tap to diagnose. */
    fun syncToWatch(onResult: (WearSyncManager.Result) -> Unit) = viewModelScope.launch {
        onResult(WearSyncManager.push(getApplication(), tasks.exportData()))
    }
}
