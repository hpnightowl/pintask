package com.hpnightowl.pintask.data.backup

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Owns the single per-device recovery key. The key is generated from [java.security.SecureRandom]
 * on first use and stored wrapped by a non-extractable Android Keystore key, so it never sits in
 * DataStore in the clear.
 */
class RecoveryKeyManager(private val context: Context) {
    private val wrappedKeyPref = stringPreferencesKey("recovery_key_wrapped")

    val hasKey: Flow<Boolean> = context.securityStore.data.map { it[wrappedKeyPref] != null }

    suspend fun getKey(): String? = context.securityStore.data
        .first()[wrappedKeyPref]
        ?.let { KeystoreCrypto.unwrap(it) }

    suspend fun generateIfAbsent(): String = getKey() ?: BackupCrypto.generateRecoveryKey().also { storeWrapped(it) }

    suspend fun regenerate(): String = BackupCrypto.generateRecoveryKey().also { storeWrapped(it) }

    private suspend fun storeWrapped(key: String) {
        val wrapped = KeystoreCrypto.wrap(key)
        context.securityStore.edit { it[wrappedKeyPref] = wrapped }
    }
}
