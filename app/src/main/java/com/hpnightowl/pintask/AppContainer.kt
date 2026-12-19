package com.hpnightowl.pintask

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.hpnightowl.pintask.data.backup.BackupRepositoryImpl
import com.hpnightowl.pintask.data.backup.RecoveryKeyManager
import com.hpnightowl.pintask.data.model.AppData
import com.hpnightowl.pintask.data.model.TaskList
import com.hpnightowl.pintask.data.repository.TaskDataListener
import com.hpnightowl.pintask.data.repository.TaskRepositoryImpl
import com.hpnightowl.pintask.data.repository.WaterRepositoryImpl
import com.hpnightowl.pintask.domain.PinnedListNotifier
import com.hpnightowl.pintask.domain.repository.BackupRepository
import com.hpnightowl.pintask.domain.repository.TaskRepository
import com.hpnightowl.pintask.domain.repository.WaterRepository
import com.hpnightowl.pintask.notification.PinNotificationManager
import com.hpnightowl.pintask.recurrence.RolloverScheduler
import com.hpnightowl.pintask.recurrence.RolloverWorker
import com.hpnightowl.pintask.reminder.ReminderScheduler
import com.hpnightowl.pintask.sync.WearSyncManager
import com.hpnightowl.pintask.ui.AppServices
import com.hpnightowl.pintask.water.WaterScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

// The file name is load-bearing: every installed version keeps its data in "pintask_data".
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pintask_data")

class AppContainer(private val context: Context) {
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val taskRepository: TaskRepository = TaskRepositoryImpl(
        dataStore = context.dataStore,
        ioDispatcher = Dispatchers.IO,
        syncScope = applicationScope,
        listener = object : TaskDataListener {
            override suspend fun onDataSnapshot(data: AppData) {
                WearSyncManager.push(context, data)
            }

            override suspend fun onReminderInputsChanged(data: AppData) {
                ReminderScheduler.reconcile(context, data)
            }
        }
    )

    /** Pinned lists live in the notification shade. */
    private val pinnedLists: PinnedListNotifier = object : PinnedListNotifier {
        override fun pin(list: TaskList) = PinNotificationManager.pinList(context, list)

        override fun update(list: TaskList) = PinNotificationManager.updateList(context, list)

        override fun unpin(listId: String) = PinNotificationManager.unpinList(context, listId)
    }

    /** Every water change reschedules the reminder check and refreshes the progress notification. */
    val waterRepository: WaterRepository = WaterRepositoryImpl(
        dataStore = context.dataStore,
        ioDispatcher = Dispatchers.IO,
        listener = { data -> WaterScheduler.apply(context, data) }
    )

    val appServices = AppServices(taskRepository, pinnedLists, waterRepository, applicationScope)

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
