package com.hpnightowl.pintask.ui.screen

import android.content.ClipData
import android.content.Intent
import android.os.PersistableBundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hpnightowl.pintask.R
import com.hpnightowl.pintask.data.backup.BackupCrypto
import com.hpnightowl.pintask.domain.repository.RestorePreview
import com.hpnightowl.pintask.sync.WearSyncManager
import com.hpnightowl.pintask.ui.resources.Res
import com.hpnightowl.pintask.ui.resources.action_cancel
import com.hpnightowl.pintask.ui.resources.action_close
import com.hpnightowl.pintask.ui.resources.action_copy_and_close
import com.hpnightowl.pintask.ui.resources.action_restore
import com.hpnightowl.pintask.ui.resources.backup_enter_key_title
import com.hpnightowl.pintask.ui.resources.backup_key_hint
import com.hpnightowl.pintask.ui.resources.backup_key_message
import com.hpnightowl.pintask.ui.resources.backup_key_title
import com.hpnightowl.pintask.ui.resources.backup_restore_message
import com.hpnightowl.pintask.ui.resources.backup_restore_title
import com.hpnightowl.pintask.ui.resources.badge_coming_soon
import com.hpnightowl.pintask.ui.resources.ic_backup
import com.hpnightowl.pintask.ui.resources.ic_check
import com.hpnightowl.pintask.ui.resources.ic_key
import com.hpnightowl.pintask.ui.resources.ic_refresh
import com.hpnightowl.pintask.ui.resources.ic_restore
import com.hpnightowl.pintask.ui.resources.ic_watch
import com.hpnightowl.pintask.ui.resources.settings_auto_sync
import com.hpnightowl.pintask.ui.resources.settings_auto_sync_desc
import com.hpnightowl.pintask.ui.resources.settings_auto_sync_to
import com.hpnightowl.pintask.ui.resources.settings_backup
import com.hpnightowl.pintask.ui.resources.settings_backup_desc
import com.hpnightowl.pintask.ui.resources.settings_backup_setup
import com.hpnightowl.pintask.ui.resources.settings_create_backup
import com.hpnightowl.pintask.ui.resources.settings_regenerate_key
import com.hpnightowl.pintask.ui.resources.settings_regenerate_key_desc
import com.hpnightowl.pintask.ui.resources.settings_restore_backup
import com.hpnightowl.pintask.ui.resources.settings_sync_now
import com.hpnightowl.pintask.ui.resources.settings_sync_watch
import com.hpnightowl.pintask.ui.resources.settings_sync_watch_desc
import com.hpnightowl.pintask.ui.resources.settings_view_key
import com.hpnightowl.pintask.ui.resources.settings_watch
import com.hpnightowl.pintask.viewmodel.BackupViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The Android-only part of Settings: encrypted backup through the Storage Access Framework, the
 * Keystore-held recovery key, and the Wear OS push. The shared [SettingsScreen] places these
 * between Appearance and Support.
 */
@Composable
fun ColumnScope.AndroidSettingsSections() {
    // Held as a local rather than a parameter: a ViewModel is inherently unstable.
    val backupViewModel: BackupViewModel = viewModel()
    val hasKey by backupViewModel.hasKey.collectAsStateWithLifecycle()
    val autoSync by backupViewModel.autoSyncEnabled.collectAsStateWithLifecycle()
    val syncLocation by backupViewModel.syncLocationName.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Used where a string is needed outside composition (callbacks, launcher arguments).
    val resources = LocalResources.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    var shownKey by remember { mutableStateOf<String?>(null) }
    var restorePreview by remember { mutableStateOf<RestorePreview?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var restoreKeyInput by remember { mutableStateOf("") }

    fun showToast(@StringRes messageId: Int) = Toast.makeText(context, messageId, Toast.LENGTH_SHORT).show()

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        uri?.let {
            backupViewModel.createBackup(it) { result ->
                showToast(
                    if (result.isSuccess) {
                        R.string.toast_backup_saved
                    } else {
                        R.string.toast_backup_failed
                    }
                )
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> pendingRestoreUri = uri }

    val syncLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            backupViewModel.enableAutoSync(it) { showToast(R.string.toast_autosync_on) }
        }
    }

    shownKey?.let { key ->
        RecoveryKeyDialog(key, onCopy = {
            scope.launch { clipboard.setClipEntry(ClipEntry(sensitiveClip(key))) }
        }) { shownKey = null }
    }

    pendingRestoreUri?.let { uri ->
        RestoreKeyPrompt(
            value = restoreKeyInput,
            onValueChange = { restoreKeyInput = it },
            onConfirm = {
                backupViewModel.readBackup(uri, restoreKeyInput) { result ->
                    result.fold(onSuccess = { restorePreview = it }, onFailure = {
                        Toast
                            .makeText(
                                context,
                                resources.getString(restoreErrorMessage(it)),
                                Toast.LENGTH_LONG
                            ).show()
                    })
                    pendingRestoreUri = null
                    restoreKeyInput = ""
                }
            },
            onDismiss = {
                pendingRestoreUri = null
                restoreKeyInput = ""
            }
        )
    }

    restorePreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { restorePreview = null },
            title = { Text(stringResource(Res.string.backup_restore_title)) },
            text = {
                Text(
                    stringResource(
                        Res.string.backup_restore_message,
                        preview.newLists,
                        preview.overwrittenLists,
                        preview.totalTasks
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    backupViewModel.commitRestore(preview) {
                        showToast(R.string.toast_backup_restored)
                    }
                    restorePreview = null
                }) { Text(stringResource(Res.string.action_restore)) }
            },
            dismissButton = {
                TextButton(onClick = { restorePreview = null }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            }
        )
    }

    SectionLabel(stringResource(Res.string.settings_backup))
    SettingsCard {
        Text(
            stringResource(Res.string.settings_backup_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        if (!hasKey) {
            FilledActionRow(
                stringResource(Res.string.settings_backup_setup),
                Res.drawable.ic_check
            ) { backupViewModel.generateKey { shownKey = it } }
        } else {
            ToggleRow(
                stringResource(Res.string.settings_auto_sync),
                syncLocation?.let { stringResource(Res.string.settings_auto_sync_to, it) }
                    ?: stringResource(Res.string.settings_auto_sync_desc),
                autoSync
            ) { enabled ->
                if (enabled) {
                    syncLocationLauncher.launch(
                        resources.getString(R.string.backup_sync_filename)
                    )
                } else {
                    backupViewModel.disableAutoSync()
                }
            }
            if (autoSync) {
                RowDivider()
                ActionRow(
                    stringResource(Res.string.settings_sync_now),
                    Res.drawable.ic_refresh
                ) {
                    backupViewModel.syncNow { result ->
                        showToast(
                            if (result.isSuccess) {
                                R.string.toast_synced
                            } else {
                                R.string.toast_sync_failed
                            }
                        )
                    }
                }
            }
            RowDivider()
            ActionRow(
                stringResource(Res.string.settings_create_backup),
                Res.drawable.ic_backup
            ) {
                createBackupLauncher.launch(
                    resources.getString(R.string.backup_default_filename)
                )
            }
            RowDivider()
            ActionRow(
                stringResource(Res.string.settings_restore_backup),
                Res.drawable.ic_restore
            ) { openBackupLauncher.launch(arrayOf("*/*")) }
            RowDivider()
            ActionRow(
                stringResource(Res.string.settings_view_key),
                Res.drawable.ic_key
            ) { backupViewModel.viewKey { shownKey = it } }
            RowDivider()
            ActionRow(
                stringResource(Res.string.settings_regenerate_key),
                Res.drawable.ic_refresh,
                subtitle = stringResource(Res.string.settings_regenerate_key_desc)
            ) { backupViewModel.regenerateKey { shownKey = it } }
        }
    }

    SectionLabel(
        stringResource(Res.string.settings_watch),
        stringResource(Res.string.badge_coming_soon)
    )
    SettingsCard {
        Text(
            stringResource(Res.string.settings_sync_watch_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        RowDivider()
        ActionRow(stringResource(Res.string.settings_sync_watch), Res.drawable.ic_watch) {
            backupViewModel.syncToWatch { showToast(watchSyncMessage(it)) }
        }
    }
}

@Composable
private fun RecoveryKeyDialog(key: String, onCopy: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.backup_key_title)) },
        text = {
            Column {
                Text(
                    stringResource(Res.string.backup_key_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        BackupCrypto.format(key),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onCopy()
                onDismiss()
            }) {
                Text(stringResource(Res.string.action_copy_and_close))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_close)) }
        }
    )
}

@Composable
private fun RestoreKeyPrompt(
    value: String,
    onValueChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.backup_enter_key_title)) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(stringResource(Res.string.backup_key_hint)) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = value.isNotBlank()) {
                Text(stringResource(Res.string.action_restore))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        }
    )
}

/**
 * Flags the copied key so the system clipboard preview redacts it instead of rendering it
 * on screen. The literal is [android.content.ClipDescription.EXTRA_IS_SENSITIVE], which is
 * API 33+; setting it by name also reaches OEM clipboards that honoured it earlier.
 */
private fun sensitiveClip(key: String): ClipData =
    ClipData.newPlainText("pintask recovery key", BackupCrypto.format(key)).apply {
        description.extras = PersistableBundle().apply {
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
    }

@StringRes
private fun watchSyncMessage(result: WearSyncManager.Result): Int = when (result) {
    WearSyncManager.Result.Pushed -> R.string.toast_watch_synced
    WearSyncManager.Result.NoWatch -> R.string.toast_watch_none
    WearSyncManager.Result.TooLarge -> R.string.toast_watch_too_large
    is WearSyncManager.Result.Failed -> R.string.toast_watch_failed
}

/** Stays generic in the else branch: the exception can carry a path or provider detail. */
@StringRes
private fun restoreErrorMessage(error: Throwable): Int = when (error) {
    is BackupCrypto.BadKeyException -> R.string.error_bad_key
    is BackupCrypto.BadFormatException -> R.string.error_bad_format
    is BackupCrypto.UnsupportedFormatException -> R.string.error_unsupported_format
    else -> R.string.error_restore_generic
}
