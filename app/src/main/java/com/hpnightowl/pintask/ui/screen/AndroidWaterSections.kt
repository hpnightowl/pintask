package com.hpnightowl.pintask.ui.screen

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.data.model.WaterSettings
import com.hpnightowl.pintask.data.model.formatMinuteOfDay
import com.hpnightowl.pintask.ui.resources.Res
import com.hpnightowl.pintask.ui.resources.ic_open_in_new
import com.hpnightowl.pintask.ui.resources.ic_water_drop
import com.hpnightowl.pintask.ui.resources.water_ends
import com.hpnightowl.pintask.ui.resources.water_fullscreen
import com.hpnightowl.pintask.ui.resources.water_fullscreen_blocked
import com.hpnightowl.pintask.ui.resources.water_fullscreen_desc
import com.hpnightowl.pintask.ui.resources.water_pinned
import com.hpnightowl.pintask.ui.resources.water_pinned_desc
import com.hpnightowl.pintask.ui.resources.water_remind
import com.hpnightowl.pintask.ui.resources.water_remind_desc
import com.hpnightowl.pintask.ui.resources.water_reminders
import com.hpnightowl.pintask.ui.resources.water_starts
import com.hpnightowl.pintask.ui.resources.water_test
import com.hpnightowl.pintask.water.WaterNotifications
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val HOUR = 60
private const val LAST_END_MINUTE = 23 * HOUR

/** Android's part of the Water screen: reminders, the full-screen alert and the progress notification. */
@Composable
fun ColumnScope.AndroidWaterSections(settings: WaterSettings, update: ((WaterSettings) -> WaterSettings) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // A change that needs the notification permission waits here until Android answers.
    var pending by remember { mutableStateOf<((WaterSettings) -> WaterSettings)?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pending?.takeIf { granted }?.let(update)
        pending = null
    }
    fun withNotifications(change: (WaterSettings) -> WaterSettings) {
        if (canPostNotifications(context)) {
            update(change)
        } else {
            pending = change
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Re-read on return from Android settings, where the user may have allowed it.
    var fullScreenAllowed by remember { mutableStateOf(WaterNotifications.canUseFullScreen(context)) }
    LifecycleResumeEffect(Unit) {
        fullScreenAllowed = WaterNotifications.canUseFullScreen(context)
        onPauseOrDispose {}
    }

    SectionLabel(stringResource(Res.string.water_reminders))
    SettingsCard {
        ToggleRow(
            stringResource(Res.string.water_remind),
            stringResource(Res.string.water_remind_desc),
            settings.remindersOn
        ) { on ->
            if (on) withNotifications { it.copy(remindersOn = true) } else update { it.copy(remindersOn = false) }
        }

        if (settings.remindersOn) {
            Gap()
            val start = settings.dayStartMinute
            val end = settings.dayEndMinute
            StepperRow(
                title = stringResource(Res.string.water_starts),
                value = formatMinuteOfDay(start),
                canDecrease = start >= HOUR,
                canIncrease = start + HOUR <= end - WaterSettings.MIN_ACTIVE_MINUTES,
                onDecrease = { update { it.copy(dayStartMinute = it.dayStartMinute - HOUR) } },
                onIncrease = { update { it.copy(dayStartMinute = it.dayStartMinute + HOUR) } }
            )
            StepperRow(
                title = stringResource(Res.string.water_ends),
                value = formatMinuteOfDay(end),
                canDecrease = end - HOUR >= start + WaterSettings.MIN_ACTIVE_MINUTES,
                canIncrease = end + HOUR <= LAST_END_MINUTE,
                onDecrease = { update { it.copy(dayEndMinute = it.dayEndMinute - HOUR) } },
                onIncrease = { update { it.copy(dayEndMinute = it.dayEndMinute + HOUR) } }
            )
            Gap()
            ToggleRow(
                stringResource(Res.string.water_fullscreen),
                stringResource(Res.string.water_fullscreen_desc),
                settings.fullScreen
            ) { on ->
                update { it.copy(fullScreen = on) }
                if (on && !WaterNotifications.canUseFullScreen(context)) openFullScreenSettings(context)
            }
            if (settings.fullScreen && !fullScreenAllowed) {
                Spacer(Modifier.height(8.dp))
                ActionRow(
                    label = stringResource(Res.string.water_fullscreen_blocked),
                    icon = Res.drawable.ic_open_in_new,
                    onClick = { openFullScreenSettings(context) }
                )
            }
            Gap()
            ActionRow(stringResource(Res.string.water_test), Res.drawable.ic_water_drop) {
                scope.launch {
                    WaterNotifications.postReminder(context, context.appContainer.waterRepository.current())
                }
            }
        }
        Gap()
        ToggleRow(
            stringResource(Res.string.water_pinned),
            stringResource(Res.string.water_pinned_desc),
            settings.pinned
        ) { on -> if (on) withNotifications { it.copy(pinned = true) } else update { it.copy(pinned = false) } }
    }
}

@Composable
private fun Gap() {
    Spacer(Modifier.height(12.dp))
    RowDivider()
    Spacer(Modifier.height(12.dp))
}

private fun canPostNotifications(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
    PackageManager.PERMISSION_GRANTED

/** Android 14+: the per-app "Full screen notifications" page. Earlier versions allow it already. */
private fun openFullScreenSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
    context.startActivity(
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, "package:${context.packageName}".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}
