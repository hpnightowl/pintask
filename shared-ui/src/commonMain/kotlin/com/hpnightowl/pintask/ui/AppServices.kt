package com.hpnightowl.pintask.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.hpnightowl.pintask.domain.PinnedListNotifier
import com.hpnightowl.pintask.domain.repository.TaskRepository
import com.hpnightowl.pintask.domain.repository.WaterRepository
import kotlinx.coroutines.CoroutineScope

/**
 * Everything the shared screens need from the platform, built once per process by each app
 * and provided through [LocalAppServices].
 */
class AppServices(
    val taskRepository: TaskRepository,
    val pinnedLists: PinnedListNotifier,
    val waterRepository: WaterRepository,
    /** Outlives every screen, for writes that must finish after the screen closes. */
    val applicationScope: CoroutineScope,
)

val LocalAppServices = staticCompositionLocalOf<AppServices> {
    error("AppServices not provided: wrap the UI in CompositionLocalProvider(LocalAppServices provides …)")
}
