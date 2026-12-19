package com.hpnightowl.pintask.domain.repository

import android.net.Uri
import kotlinx.coroutines.flow.Flow

/** File-based backup through the Storage Access Framework. The merge rules live in :shared. */
interface BackupRepository {
    suspend fun createBackup(destination: Uri): Result<Unit>

    suspend fun readBackup(source: Uri, recoveryKey: String): Result<RestorePreview>

    suspend fun commitRestore(preview: RestorePreview)

    val autoSyncEnabled: Flow<Boolean>
    val syncLocationName: Flow<String?>

    suspend fun enableAutoSync(destination: Uri)

    suspend fun disableAutoSync()

    suspend fun syncNow(): Result<Unit>
}
