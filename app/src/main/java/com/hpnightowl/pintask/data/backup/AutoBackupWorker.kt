package com.hpnightowl.pintask.data.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hpnightowl.pintask.appContainer

class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val result = applicationContext.appContainer.backupRepository.syncNow()
        return if (result.isSuccess) Result.success() else Result.retry()
    }
}
