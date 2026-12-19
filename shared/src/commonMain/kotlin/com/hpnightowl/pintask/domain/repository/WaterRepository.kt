package com.hpnightowl.pintask.domain.repository

import com.hpnightowl.pintask.data.model.WaterData
import com.hpnightowl.pintask.data.model.WaterSettings
import kotlinx.coroutines.flow.Flow

/** Water intake and its settings. Kept apart from lists: it is not part of backups or watch sync. */
interface WaterRepository {
    val water: Flow<WaterData>

    suspend fun current(): WaterData

    /** Logs a drink of [ml], or one glass of the configured size. */
    suspend fun addDrink(ml: Int? = null)

    suspend fun removeEntry(id: String)

    suspend fun updateSettings(transform: (WaterSettings) -> WaterSettings)

    /** Holds reminders off until [untilMillis] (snooze, or spacing after a reminder). */
    suspend fun setQuietUntil(untilMillis: Long)
}
