package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.orivelleDataStore by preferencesDataStore(name = "orivelle_prefs")

data class LocalAppPreferences(
    val themeMode: String = "system",
    val language: String = "en-IN",
    val timeZone: String = "Asia/Kolkata",
    val showQuickNotesCard: Boolean = true,
    val showWeeklyOverviewCard: Boolean = true,
    val showRecentVaultCard: Boolean = true
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val TIME_ZONE = stringPreferencesKey("time_zone")
        val SHOW_QUICK_NOTES = booleanPreferencesKey("show_quick_notes")
        val SHOW_WEEKLY_OVERVIEW = booleanPreferencesKey("show_weekly_overview")
        val SHOW_RECENT_VAULT = booleanPreferencesKey("show_recent_vault")
    }

    val preferences: Flow<LocalAppPreferences> = context.orivelleDataStore.data.map { prefs ->
        LocalAppPreferences(
            themeMode = prefs[Keys.THEME_MODE] ?: "system",
            language = prefs[Keys.LANGUAGE] ?: "en-IN",
            timeZone = prefs[Keys.TIME_ZONE] ?: "Asia/Kolkata",
            showQuickNotesCard = prefs[Keys.SHOW_QUICK_NOTES] ?: true,
            showWeeklyOverviewCard = prefs[Keys.SHOW_WEEKLY_OVERVIEW] ?: true,
            showRecentVaultCard = prefs[Keys.SHOW_RECENT_VAULT] ?: true
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.orivelleDataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setLanguage(lang: String) {
        context.orivelleDataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setTimeZone(tz: String) {
        context.orivelleDataStore.edit { it[Keys.TIME_ZONE] = tz }
    }

    suspend fun updateDashboardWidgets(
        showQuickNotes: Boolean,
        showWeeklyOverview: Boolean,
        showRecentVault: Boolean
    ) {
        context.orivelleDataStore.edit {
            it[Keys.SHOW_QUICK_NOTES] = showQuickNotes
            it[Keys.SHOW_WEEKLY_OVERVIEW] = showWeeklyOverview
            it[Keys.SHOW_RECENT_VAULT] = showRecentVault
        }
    }

    suspend fun clearAll() {
        context.orivelleDataStore.edit { it.clear() }
    }
}
