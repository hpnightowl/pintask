package com.hpnightowl.pintask.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.hpnightowl.pintask.data.repository.TaskRepositoryImpl
import com.hpnightowl.pintask.data.repository.WaterRepositoryImpl
import com.hpnightowl.pintask.domain.PinnedListNotifier
import com.hpnightowl.pintask.ui.AppServices
import com.hpnightowl.pintask.ui.LocalAppServices
import com.hpnightowl.pintask.ui.PintaskApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okio.Path.Companion.toOkioPath
import java.io.File

private const val VERSION_NAME = "1.3.0"

/**
 * Where pintask keeps its data on this computer. `-Dpintask.dataDir=…` overrides it, which is
 * how tests and a second profile avoid touching the real data.
 */
internal fun dataDirectory(): File {
    System.getProperty("pintask.dataDir")?.let { return File(it) }
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val home = System.getProperty("user.home")
    return when {
        "win" in os -> File(System.getenv("APPDATA") ?: "$home\\AppData\\Roaming", "pintask")
        "mac" in os -> File(home, "Library/Application Support/pintask")
        else -> File(System.getenv("XDG_DATA_HOME") ?: "$home/.local/share", "pintask")
    }
}

fun main() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val dataStore = PreferenceDataStoreFactory.createWithPath(
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        produceFile = {
            File(dataDirectory().apply { mkdirs() }, "pintask_data.preferences_pb").toOkioPath()
        }
    )
    val services = AppServices(
        taskRepository = TaskRepositoryImpl(dataStore, Dispatchers.IO, applicationScope),
        pinnedLists = PinnedListNotifier.None,
        waterRepository = WaterRepositoryImpl(dataStore, Dispatchers.IO),
        applicationScope = applicationScope,
    )

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "pintask",
            state = rememberWindowState(width = 460.dp, height = 820.dp),
        ) {
            CompositionLocalProvider(LocalAppServices provides services) {
                PintaskApp(versionName = VERSION_NAME)
            }
        }
    }
}
