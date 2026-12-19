package com.hpnightowl.pintask

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hpnightowl.pintask.notification.PinNotificationManager
import com.hpnightowl.pintask.ui.LocalAppServices
import com.hpnightowl.pintask.ui.PintaskApp
import com.hpnightowl.pintask.ui.screen.AndroidSettingsSections
import com.hpnightowl.pintask.ui.screen.AndroidWaterSections
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        PinNotificationManager.ensureChannel(this)

        setContent {
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_START) {
                        appContainer.applicationScope.launch { appContainer.onAppForegrounded() }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            CompositionLocalProvider(LocalAppServices provides appContainer.appServices) {
                PintaskApp(
                    versionName = BuildConfig.VERSION_NAME,
                    settingsSections = { AndroidSettingsSections() },
                    waterSections = { settings, update -> AndroidWaterSections(settings, update) },
                    onDarkThemeChanged = { isDark ->
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.auto(
                                Color.TRANSPARENT,
                                Color.TRANSPARENT
                            ) { isDark },
                            navigationBarStyle = SystemBarStyle.auto(
                                NAV_BAR_SCRIM_LIGHT,
                                NAV_BAR_SCRIM_DARK
                            ) { isDark }
                        )
                    }
                )
            }
        }
    }

    private companion object {
        val NAV_BAR_SCRIM_LIGHT = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val NAV_BAR_SCRIM_DARK = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
