package com.hpnightowl.pintask.data.backup

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

internal val Context.securityStore: DataStore<Preferences> by preferencesDataStore(
    name = "pintask_security"
)
