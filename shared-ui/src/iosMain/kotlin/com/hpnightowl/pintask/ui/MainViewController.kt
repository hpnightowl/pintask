package com.hpnightowl.pintask.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.window.ComposeUIViewController
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.hpnightowl.pintask.data.repository.TaskRepositoryImpl
import com.hpnightowl.pintask.data.repository.WaterRepositoryImpl
import com.hpnightowl.pintask.domain.PinnedListNotifier
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import okio.Path.Companion.toPath
import platform.Foundation.NSBundle
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIViewController

/**
 * Built once per process: DataStore allows a single instance per file, and SwiftUI may ask for
 * the view controller more than once.
 */
private val iosServices: AppServices by lazy {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val dataStore = PreferenceDataStoreFactory.createWithPath(
        produceFile = { "${documentsDirectory()}/pintask_data.preferences_pb".toPath() }
    )
    AppServices(
        taskRepository = TaskRepositoryImpl(dataStore, Dispatchers.IO, scope),
        pinnedLists = PinnedListNotifier.None,
        waterRepository = WaterRepositoryImpl(dataStore, Dispatchers.IO),
        applicationScope = scope,
    )
}

@OptIn(ExperimentalForeignApi::class)
private fun documentsDirectory(): String {
    val url = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    return requireNotNull(url?.path) { "No documents directory" }
}

/** The iOS entry point: an Xcode app hosts this view controller (UIViewControllerRepresentable). */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController = ComposeUIViewController {
    val version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String
    CompositionLocalProvider(LocalAppServices provides iosServices) {
        PintaskApp(versionName = version.orEmpty())
    }
}
