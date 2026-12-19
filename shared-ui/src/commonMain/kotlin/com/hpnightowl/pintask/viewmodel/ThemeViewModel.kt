package com.hpnightowl.pintask.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hpnightowl.pintask.domain.repository.TaskRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Appearance preferences, split out of [HomeViewModel] because two unrelated screens need them:
 * the activity, to pick the theme before any screen composes, and Settings, to change it.
 *
 * All state is derived from the repository, so separate instances per owner stay consistent.
 */
class ThemeViewModel(private val repository: TaskRepository) : ViewModel() {

    val themeMode: StateFlow<String> = repository.themeMode.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        "system"
    )

    val dynamicColor: StateFlow<Boolean> = repository.dynamicColor.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        false
    )

    val homeLayoutV2: StateFlow<Boolean> = repository.homeLayoutV2.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        false
    )

    fun setThemeMode(mode: String) = viewModelScope.launch { repository.setThemeMode(mode) }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { repository.setDynamicColor(enabled) }

    fun setHomeLayoutV2(enabled: Boolean) = viewModelScope.launch { repository.setHomeLayoutV2(enabled) }
}
