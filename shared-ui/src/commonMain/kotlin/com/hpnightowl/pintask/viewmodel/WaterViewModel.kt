package com.hpnightowl.pintask.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hpnightowl.pintask.data.model.WaterEntry
import com.hpnightowl.pintask.data.model.WaterRules
import com.hpnightowl.pintask.data.model.WaterSettings
import com.hpnightowl.pintask.domain.repository.WaterRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlin.time.Clock

@Immutable
data class WaterToday(
    val settings: WaterSettings,
    val totalMl: Int,
    /** Today's drinks, newest first. */
    val entries: ImmutableList<WaterEntry>,
) {
    val progress: Float get() = if (settings.goalMl <= 0) 0f else (totalMl.toFloat() / settings.goalMl).coerceIn(0f, 1f)
    val percent: Int get() = if (settings.goalMl <= 0) 0 else totalMl * 100 / settings.goalMl
}

class WaterViewModel(private val repository: WaterRepository) : ViewModel() {
    private fun zone(): TimeZone = TimeZoneContext.System.currentTimeZone()

    // Re-evaluated every minute so "today" turns over at midnight on a screen left open.
    private val today = flow {
        while (true) {
            emit(WaterRules.dateOf(Clock.System.now().toEpochMilliseconds(), zone()))
            delay(60_000L)
        }
    }.distinctUntilChanged()

    /** Null until the first read. */
    val state: StateFlow<WaterToday?> = combine(repository.water, today) { data, date ->
        val entries = WaterRules.entriesOn(data, date, zone())
        WaterToday(data.settings, entries.sumOf { it.ml }, entries.sortedByDescending { it.atMillis }.toImmutableList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun addDrink(ml: Int? = null) {
        viewModelScope.launch { repository.addDrink(ml) }
    }

    fun removeEntry(id: String) {
        viewModelScope.launch { repository.removeEntry(id) }
    }

    fun updateSettings(transform: (WaterSettings) -> WaterSettings) {
        viewModelScope.launch { repository.updateSettings(transform) }
    }
}
