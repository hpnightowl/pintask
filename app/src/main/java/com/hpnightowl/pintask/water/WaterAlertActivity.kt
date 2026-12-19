package com.hpnightowl.pintask.water

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.data.model.WaterRules
import com.hpnightowl.pintask.ui.rememberIsDarkTheme
import com.hpnightowl.pintask.ui.resources.Res
import com.hpnightowl.pintask.ui.resources.ic_water_drop
import com.hpnightowl.pintask.ui.resources.water_add
import com.hpnightowl.pintask.ui.resources.water_alert_dismiss
import com.hpnightowl.pintask.ui.resources.water_alert_progress
import com.hpnightowl.pintask.ui.resources.water_alert_snooze
import com.hpnightowl.pintask.ui.resources.water_alert_title
import com.hpnightowl.pintask.ui.theme.PintaskTheme
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZoneContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The full-screen water reminder, launched by the notification's full-screen intent when the
 * device is locked or the screen is off. Every button closes it.
 */
class WaterAlertActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        enableEdgeToEdge()

        val container = appContainer
        setContent {
            val themeMode by container.taskRepository.themeMode.collectAsStateWithLifecycle("system")
            val data by container.waterRepository.water.collectAsStateWithLifecycle(null)
            PintaskTheme(darkTheme = rememberIsDarkTheme(themeMode), dynamicColor = false) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.primaryContainer) {
                    val water = data ?: return@Surface
                    val zone = TimeZoneContext.System.currentTimeZone()
                    val total = WaterRules.totalOn(water, WaterRules.dateOf(System.currentTimeMillis(), zone), zone)
                    val goal = water.settings.goalMl
                    Column(
                        Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            painterResource(Res.drawable.ic_water_drop),
                            null,
                            Modifier.size(96.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(24.dp))
                        Text(
                            stringResource(Res.string.water_alert_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(Res.string.water_alert_progress, total, goal),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(16.dp))
                        LinearProgressIndicator(
                            progress = { if (goal <= 0) 0f else (total.toFloat() / goal).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                            trackColor = MaterialTheme.colorScheme.surface
                        )
                        Spacer(Modifier.height(40.dp))
                        Button(onClick = { close { container.waterRepository.addDrink() } }, Modifier.fillMaxWidth()) {
                            Text(stringResource(Res.string.water_add, water.settings.glassMl))
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                close {
                                    container.waterRepository.setQuietUntil(
                                        System.currentTimeMillis() + WaterRules.SNOOZE_MILLIS
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(Res.string.water_alert_snooze)) }
                        TextButton(onClick = { close {} }) {
                            Text(stringResource(Res.string.water_alert_dismiss))
                        }
                    }
                }
            }
        }
    }

    private fun close(write: suspend () -> Unit) {
        WaterNotifications.cancelReminder(this)
        // The application scope, so the write finishes after the activity is gone.
        appContainer.applicationScope.launch { write() }
        finish()
    }
}
