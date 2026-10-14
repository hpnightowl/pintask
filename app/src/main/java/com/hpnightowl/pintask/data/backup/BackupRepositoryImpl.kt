package com.hpnightowl.pintask.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.hpnightowl.pintask.data.model.AppData
import com.hpnightowl.pintask.domain.repository.BackupRepository
import com.hpnightowl.pintask.domain.repository.RestorePreview
import com.hpnightowl.pintask.domain.repository.TaskRepository
import com.hpnightowl.pintask.domain.repository.mergeForRestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit

private const val SYNC_WORK = "pintask_autosync"
private val SYNC_URI = stringPreferencesKey("sync_uri")
private val SYNC_NAME = stringPreferencesKey("sync_name")
private val AUTO_SYNC = booleanPreferencesKey("auto_sync")

class BackupRepositoryImpl(
    private val context: Context,
    private val taskRepository: TaskRepository,
    private val recoveryKeyManager: RecoveryKeyManager
) : BackupRepository {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val autoSyncEnabled: Flow<Boolean> =
        context.securityStore.data.map { it[AUTO_SYNC] ?: false }

    override val syncLocationName: Flow<String?> =
        context.securityStore.data.map { it[SYNC_NAME] }

    override suspend fun createBackup(destination: Uri): Result<Unit> =
        withContext(Dispatchers.IO) { runCatching { writeEncrypted(destination) } }

    override suspend fun readBackup(source: Uri, recoveryKey: String): Result<RestorePreview> =
        withContext(Dispatchers.IO) {
            runCatching {
                val envelope =
                    context.contentResolver.openInputStream(source)?.use { it.readBytes() }
                        ?: error("Cannot open backup file")
                val plaintext = BackupCrypto.decrypt(envelope, recoveryKey)
                val incoming = json.decodeFromString<AppData>(String(plaintext))
                mergeForRestore(taskRepository.exportData(), incoming)
            }
        }

    override suspend fun commitRestore(preview: RestorePreview) {
        taskRepository.replaceData(preview.merged)
    }

    override suspend fun enableAutoSync(destination: Uri) {
        context.securityStore.edit {
            it[SYNC_URI] = destination.toString()
            it[SYNC_NAME] = displayName(destination)
            it[AUTO_SYNC] = true
        }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(1, TimeUnit.DAYS).build()
        WorkManager
            .getInstance(context)
            .enqueueUniquePeriodicWork(SYNC_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
        syncNow()
    }

    override suspend fun disableAutoSync() {
        context.securityStore.edit { it[AUTO_SYNC] = false }
        WorkManager.getInstance(context).cancelUniqueWork(SYNC_WORK)
    }

    override suspend fun syncNow(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = context.securityStore.data
                .first()[SYNC_URI]
                ?.let(Uri::parse)
                ?: error("No sync location set")
            writeEncrypted(uri)
        }
    }

    private suspend fun writeEncrypted(destination: Uri) {
        val key = recoveryKeyManager.getKey() ?: error("No recovery key set")
        val plaintext = json.encodeToString(taskRepository.exportData()).toByteArray()
        val envelope = BackupCrypto.encrypt(plaintext, key)
        context.contentResolver.openOutputStream(destination, "wt")?.use { it.write(envelope) }
            ?: error("Cannot open destination")
    }

    private fun displayName(uri: Uri): String = runCatching {
        context.contentResolver
            .query(
                uri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull() ?: uri.lastPathSegment ?: "backup"
}
