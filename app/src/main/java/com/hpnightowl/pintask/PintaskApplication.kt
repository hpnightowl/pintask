package com.hpnightowl.pintask

import android.app.Application
import android.content.Context
import com.hpnightowl.pintask.recurrence.RolloverScheduler
import com.hpnightowl.pintask.recurrence.RolloverWorker
import com.hpnightowl.pintask.sync.WearSyncManager
import kotlinx.coroutines.launch

class PintaskApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.applicationScope.launch {
            runCatching { RolloverWorker.applyRollover(this@PintaskApplication) }
            RolloverScheduler.ensureScheduled(this@PintaskApplication)

            // Otherwise a watch app installed after the phone's last edit stays empty until
            // the next write, which reads exactly like sync being broken.
            runCatching {
                WearSyncManager.push(
                    this@PintaskApplication,
                    container.taskRepository.exportData()
                )
            }
        }
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as PintaskApplication).container
