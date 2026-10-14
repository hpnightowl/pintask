package com.hpnightowl.pintask.ui.screen

import android.content.ClipData
import android.content.Intent
import android.os.PersistableBundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hpnightowl.pintask.BuildConfig
import com.hpnightowl.pintask.R
import com.hpnightowl.pintask.data.backup.BackupCrypto
import com.hpnightowl.pintask.domain.repository.RestorePreview
import com.hpnightowl.pintask.sync.WearSyncManager
import com.hpnightowl.pintask.ui.component.Pill
import com.hpnightowl.pintask.viewmodel.BackupViewModel
import com.hpnightowl.pintask.viewmodel.ThemeViewModel
import kotlinx.coroutines.launch

private const val GITHUB_URL = "https://github.com/hpnightowl"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onNavigateBack: () -> Unit) {
    // Held as locals rather than parameters: ViewModels are inherently unstable, and as
    // parameters that would propagate into every caller's signature.
    val themeViewModel: ThemeViewModel = viewModel()
    val backupViewModel: BackupViewModel = viewModel()
    val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by themeViewModel.dynamicColor.collectAsStateWithLifecycle()
    val hasKey by backupViewModel.hasKey.collectAsStateWithLifecycle()
    val autoSync by backupViewModel.autoSyncEnabled.collectAsStateWithLifecycle()
    val syncLocation by backupViewModel.syncLocationName.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Used where a string is needed outside composition (callbacks, launcher arguments).
    val resources = LocalResources.current
    val clipboard = LocalClipboard.current
    val uriHandler = LocalUriHandler.current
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
            title = { Text(stringResource(R.string.backup_restore_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.backup_restore_message,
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
                }) { Text(stringResource(R.string.action_restore)) }
            },
            dismissButton = {
                TextButton(onClick = { restorePreview = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back),
                            stringResource(R.string.action_back),
                            Modifier.size(22.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionLabel(stringResource(R.string.settings_appearance))
            SettingsCard {
                Text(
                    stringResource(R.string.settings_theme),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(
                        "system" to R.string.settings_theme_system,
                        "light" to R.string.settings_theme_light,
                        "dark" to R.string.settings_theme_dark
                    ).forEach { (value, label) ->
                        FilterChip(
                            selected = themeMode == value,
                            onClick = { themeViewModel.setThemeMode(value) },
                            label = { Text(stringResource(label)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                ToggleRow(
                    stringResource(R.string.settings_material_you),
                    stringResource(R.string.settings_material_you_desc),
                    dynamicColor
                ) { themeViewModel.setDynamicColor(it) }
            }

            SectionLabel(stringResource(R.string.settings_backup))
            SettingsCard {
                Text(
                    stringResource(R.string.settings_backup_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                if (!hasKey) {
                    FilledActionRow(
                        stringResource(R.string.settings_backup_setup),
                        R.drawable.ic_check
                    ) { backupViewModel.generateKey { shownKey = it } }
                } else {
                    ToggleRow(
                        stringResource(R.string.settings_auto_sync),
                        syncLocation?.let { stringResource(R.string.settings_auto_sync_to, it) }
                            ?: stringResource(R.string.settings_auto_sync_desc),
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
                            stringResource(R.string.settings_sync_now),
                            R.drawable.ic_refresh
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
                        stringResource(R.string.settings_create_backup),
                        R.drawable.ic_backup
                    ) {
                        createBackupLauncher.launch(
                            resources.getString(R.string.backup_default_filename)
                        )
                    }
                    RowDivider()
                    ActionRow(
                        stringResource(R.string.settings_restore_backup),
                        R.drawable.ic_restore
                    ) { openBackupLauncher.launch(arrayOf("*/*")) }
                    RowDivider()
                    ActionRow(
                        stringResource(R.string.settings_view_key),
                        R.drawable.ic_key
                    ) { backupViewModel.viewKey { shownKey = it } }
                    RowDivider()
                    ActionRow(
                        stringResource(R.string.settings_regenerate_key),
                        R.drawable.ic_refresh,
                        subtitle = stringResource(R.string.settings_regenerate_key_desc)
                    ) { backupViewModel.regenerateKey { shownKey = it } }
                }
            }

            SectionLabel(
                stringResource(R.string.settings_watch),
                stringResource(R.string.badge_coming_soon)
            )
            SettingsCard {
                Text(
                    stringResource(R.string.settings_sync_watch_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                RowDivider()
                ActionRow(stringResource(R.string.settings_sync_watch), R.drawable.ic_watch) {
                    backupViewModel.syncToWatch { showToast(watchSyncMessage(it)) }
                }
            }

            SectionLabel(stringResource(R.string.settings_support))
            SettingsCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { uriHandler.openUri(GITHUB_URL) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painterResource(R.drawable.ic_favorite),
                        null,
                        Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.settings_sponsor),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            stringResource(R.string.settings_sponsor_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        painterResource(R.drawable.ic_open_in_new),
                        null,
                        Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun RecoveryKeyDialog(key: String, onCopy: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_key_title)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.backup_key_message),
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
                Text(stringResource(R.string.action_copy_and_close))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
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
        title = { Text(stringResource(R.string.backup_enter_key_title)) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(stringResource(R.string.backup_key_hint)) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = value.isNotBlank()) {
                Text(stringResource(R.string.action_restore))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ActionRow(label: String, icon: Int, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(icon),
            null,
            Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FilledActionRow(label: String, icon: Int, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Icon(painterResource(icon), null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun SectionLabel(title: String, badge: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        if (badge != null) {
            Spacer(Modifier.width(8.dp))
            Pill(badge)
        }
    }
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
