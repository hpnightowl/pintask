package com.hpnightowl.pintask.share

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hpnightowl.pintask.R
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.ui.rememberIsDarkTheme
import com.hpnightowl.pintask.ui.screen.ShareScreen
import com.hpnightowl.pintask.ui.theme.PintaskTheme
import com.hpnightowl.pintask.viewmodel.ShareViewModel
import com.hpnightowl.pintask.viewmodel.ThemeViewModel

/**
 * Entry point for the system share sheet (ACTION_SEND) and the text-selection menu
 * (ACTION_PROCESS_TEXT). Kept apart from MainActivity so sharing opens a small card over the
 * source app, without the notification-permission prompt or the full navigation graph.
 *
 * The incoming intent comes from an arbitrary app: only its text extras are read, and nothing
 * from it is forwarded or launched. For PROCESS_TEXT no result is set, so the selected text in
 * the source app is left unchanged.
 */
class ShareActivity : ComponentActivity() {
    private var sharedText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        sharedText = parse(intent)
        if (sharedText == null) {
            finishWithNothingToAdd()
            return
        }

        setContent {
            val services = appContainer.appServices
            val themeViewModel: ThemeViewModel = viewModel { ThemeViewModel(services.taskRepository) }
            val shareViewModel: ShareViewModel = viewModel {
                ShareViewModel(services.taskRepository, services.pinnedLists, services.applicationScope)
            }
            val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
            val dynamicColor by themeViewModel.dynamicColor.collectAsStateWithLifecycle()
            val uiState by shareViewModel.uiState.collectAsStateWithLifecycle()

            val isDark = rememberIsDarkTheme(themeMode)

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    // The status bar sits over the dark scrim, so its icons are always light.
                    statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                    navigationBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT
                    ) { isDark }
                )
            }

            PintaskTheme(darkTheme = isDark, dynamicColor = dynamicColor) {
                val text = sharedText ?: return@PintaskTheme
                ShareScreen(
                    sharedText = text,
                    uiState = uiState,
                    onAdd = add@{ listId, draft ->
                        // A double tap lands here twice before the activity is gone.
                        if (isFinishing) return@add
                        val listName = if (listId == null) {
                            getString(R.string.share_inbox_name)
                                .also { shareViewModel.addToNewList(it, draft) }
                        } else {
                            shareViewModel.add(listId, draft)
                            uiState?.lists?.find { it.id == listId }?.name.orEmpty()
                        }
                        Toast.makeText(
                            applicationContext,
                            getString(R.string.share_added_to, listName),
                            Toast.LENGTH_SHORT
                        ).show()
                        finish()
                    },
                    onDismiss = ::finish
                )
            }
        }
    }

    // Only reached when the caller adds FLAG_ACTIVITY_SINGLE_TOP; validated exactly like onCreate.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val parsed = parse(intent)
        if (parsed == null) finishWithNothingToAdd() else sharedText = parsed
    }

    // Unparcelling extras from another app can throw on a malformed bundle; treat that as empty.
    private fun parse(intent: Intent?): String? = runCatching {
        intent?.let {
            ShareIntentParser.parse(
                action = it.action,
                text = it.getCharSequenceExtra(Intent.EXTRA_TEXT),
                subject = it.getCharSequenceExtra(Intent.EXTRA_SUBJECT),
                processText = it.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            )
        }
    }.getOrNull()

    private fun finishWithNothingToAdd() {
        Toast.makeText(applicationContext, R.string.share_nothing_to_add, Toast.LENGTH_SHORT).show()
        finish()
    }
}
