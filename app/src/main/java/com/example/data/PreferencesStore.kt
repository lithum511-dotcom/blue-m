package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.biueDataStore by preferencesDataStore(name = "biue_chat_prefs")

data class LocalAppPrefs(
    val highQuality3D: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val devTestVerifyEnabled: Boolean = false,
    val ringtoneId: String = "cosmic_pulse"
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val HIGH_QUALITY_3D = booleanPreferencesKey("high_quality_3d")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DEV_TEST_VERIFY = booleanPreferencesKey("dev_test_verify")
        val RINGTONE_ID = stringPreferencesKey("ringtone_id")
    }

    val prefsFlow: Flow<LocalAppPrefs> = context.biueDataStore.data.map { prefs ->
        LocalAppPrefs(
            highQuality3D = prefs[Keys.HIGH_QUALITY_3D] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            devTestVerifyEnabled = prefs[Keys.DEV_TEST_VERIFY] ?: false,
            ringtoneId = prefs[Keys.RINGTONE_ID] ?: "cosmic_pulse"
        )
    }

    suspend fun setHighQuality3D(enabled: Boolean) {
        context.biueDataStore.edit { it[Keys.HIGH_QUALITY_3D] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.biueDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setDevTestVerifyEnabled(enabled: Boolean) {
        context.biueDataStore.edit { it[Keys.DEV_TEST_VERIFY] = enabled }
    }

    suspend fun setRingtoneId(ringtoneId: String) {
        context.biueDataStore.edit { it[Keys.RINGTONE_ID] = ringtoneId }
    }
}
