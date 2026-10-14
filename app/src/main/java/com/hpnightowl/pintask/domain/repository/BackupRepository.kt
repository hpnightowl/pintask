package com.hpnightowl.pintask.domain.repository

import android.net.Uri
import com.hpnightowl.pintask.data.model.AppData
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow

data class RestorePreview(val merged: AppData, val newLists: Int, val overwrittenLists: Int, val totalTasks: Int)

fun mergeForRestore(current: AppData, incoming: AppData): RestorePreview {
    val currentById = current.lists.associateBy { it.id }
    var newLists = 0
    var overwritten = 0
    val merged = currentById.toMutableMap()

    for (list in incoming.lists) {
        val existing = currentById[list.id]
        when {
            existing == null -> {
                merged[list.id] = list
                newLists++
            }

            list.lastModifiedAt > existing.lastModifiedAt -> {
                merged[list.id] = list
                overwritten++
            }
        }
    }

    val mergedData = AppData(
        version = maxOf(current.version, incoming.version),
        lists = merged.values.toImmutableList(),
        customLabels = (current.customLabels + incoming.customLabels)
            .distinct()
            .toImmutableList()
    )
    return RestorePreview(
        merged = mergedData,
        newLists = newLists,
        overwrittenLists = overwritten,
        totalTasks = mergedData.lists.sumOf { it.tasks.size }
    )
}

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
