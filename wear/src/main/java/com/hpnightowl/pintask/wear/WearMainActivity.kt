package com.hpnightowl.pintask.wear

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hpnightowl.pintask.wear.theme.WearPintaskTheme
import com.hpnightowl.pintask.wear.ui.WearTaskListScreen
import com.hpnightowl.pintask.wear.viewmodel.WearViewModel

/**
 * Single screen: the watch views and ticks tasks, and the phone owns everything else. There is
 * no navigation graph because there is nowhere to navigate to.
 */
class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WearPintaskTheme {
                val viewModel: WearViewModel = viewModel()

                // The phone may have published while this app was not running, and a watch app
                // is opened and dismissed constantly. Re-read on every resume rather than only
                // when the ViewModel is first constructed.
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                val context = LocalContext.current
                LaunchedEffect(Unit) {
                    // A tap that never reached the phone is reverted on screen; without this the
                    // revert alone looks like a misfire rather than a delivery failure.
                    viewModel.messages.collect { resId ->
                        Toast.makeText(context, resId, Toast.LENGTH_SHORT).show()
                    }
                }

                // The screen takes data and callbacks rather than the ViewModel, so it stays
                // previewable and holds nothing unstable in its signature.
                val appData by viewModel.appData.collectAsState()
                val connection by viewModel.connection.collectAsState()
                val syncing by viewModel.syncing.collectAsState()

                WearTaskListScreen(
                    data = appData,
                    connection = connection,
                    syncing = syncing,
                    onToggleTask = viewModel::toggleTask,
                    onSync = viewModel::syncNow
                )
            }
        }
    }
}
