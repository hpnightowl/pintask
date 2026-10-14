package com.hpnightowl.pintask

import android.content.Context
import com.hpnightowl.pintask.data.backup.BackupRepositoryImpl
import com.hpnightowl.pintask.data.backup.RecoveryKeyManager
import com.hpnightowl.pintask.data.repository.TaskRepositoryImpl
import com.hpnightowl.pintask.domain.repository.BackupRepository
import com.hpnightowl.pintask.domain.repository.TaskRepository
import com.hpnightowl.pintask.notification.PinNotificationManager
import com.hpnightowl.pintask.recurrence.RolloverScheduler
import com.hpnightowl.pintask.recurrence.RolloverWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(private val context: Context) {
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val taskRepository: TaskRepository = TaskRepositoryImpl(context, applicationScope)
    val recoveryKeyManager: RecoveryKeyManager = RecoveryKeyManager(context)
    val backupRepository: BackupRepository =
        BackupRepositoryImpl(context, taskRepository, recoveryKeyManager)

    /**
     * Catches an app left open across midnight and re-posts notifications the system dropped.
     * Lives here rather than in a ViewModel: it is application lifecycle work with no UI state,
     * and it has to run whether or not any particular screen is composed.
     */
    suspend fun onAppForegrounded() {
        PinNotificationManager.ensureChannel(context)
        RolloverWorker.applyRollover(context)
        RolloverScheduler.ensureScheduled(context)
        taskRepository.getPinnedLists().forEach { PinNotificationManager.pinList(context, it) }
    }
}
