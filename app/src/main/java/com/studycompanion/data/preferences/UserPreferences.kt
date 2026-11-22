package com.studycompanion.data.preferences

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemeMode(val key: String, val nightMode: Int) {
    SYSTEM("system", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
    LIGHT("light", AppCompatDelegate.MODE_NIGHT_NO),
    DARK("dark", AppCompatDelegate.MODE_NIGHT_YES);

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

@Singleton
class UserPreferences @Inject constructor(
    @ApplicationContext context: Context
) {

    private val dataStore = context.applicationContext.settingsDataStore

    val themeMode: Flow<ThemeMode> = dataStore.data.map { ThemeMode.fromKey(it[THEME_KEY]) }

    val userName: Flow<String> = dataStore.data.map { it[NAME_KEY] ?: DEFAULT_NAME }

    val reliabilityTipDismissed: Flow<Boolean> = dataStore.data.map { it[TIP_KEY] ?: false }

    val dailyGoalMinutes: Flow<Int> = dataStore.data.map { it[GOAL_KEY] ?: DEFAULT_GOAL_MINUTES }
    val morningReminderMinutes: Flow<Int> =
        dataStore.data.map { it[MORNING_KEY] ?: DEFAULT_MORNING_MINUTES }

    val dailyReadingPages: Flow<Int> =
        dataStore.data.map { it[READING_KEY] ?: DEFAULT_READING_PAGES }

    suspend fun setDailyReadingPages(pages: Int) {
        dataStore.edit { it[READING_KEY] = pages }
    }

    suspend fun setMorningReminderMinutes(minutes: Int) {
        dataStore.edit { it[MORNING_KEY] = minutes }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        dataStore.edit { it[GOAL_KEY] = minutes }
    }

    suspend fun setReliabilityTipDismissed(dismissed: Boolean) {
        dataStore.edit { it[TIP_KEY] = dismissed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_KEY] = mode.key }
    }

    suspend fun setUserName(name: String) {
        dataStore.edit { it[NAME_KEY] = name }
    }
    val activeReading: Flow<ActiveReading?> = dataStore.data.map { prefs ->
        val bookId = prefs[ACTIVE_BOOK_KEY] ?: 0L
        if (bookId == 0L) null
        else ActiveReading(bookId, prefs[ACTIVE_START_KEY] ?: System.currentTimeMillis())
    }

    suspend fun startActiveReading(bookId: Long, startedAt: Long) {
        dataStore.edit {
            it[ACTIVE_BOOK_KEY] = bookId
            it[ACTIVE_START_KEY] = startedAt
        }
    }

    suspend fun clearActiveReading() {
        dataStore.edit { it[ACTIVE_BOOK_KEY] = 0L }
    }

    companion object {
        const val DEFAULT_NAME = "Godwin"
        private val THEME_KEY = stringPreferencesKey("theme_mode")

        private val TIP_KEY = booleanPreferencesKey("reliability_tip_dismissed")
        private val NAME_KEY = stringPreferencesKey("user_name")

        const val DEFAULT_GOAL_MINUTES = 120
        private val GOAL_KEY = intPreferencesKey("daily_goal_minutes")

        const val DEFAULT_MORNING_MINUTES = 8 * 60 // 8:00 AM, stored as minutes after midnight
        private val MORNING_KEY = intPreferencesKey("morning_reminder_minutes")

        const val DEFAULT_READING_PAGES = 20
        private val READING_KEY = intPreferencesKey("daily_reading_pages")
        private val ACTIVE_BOOK_KEY = longPreferencesKey("active_reading_book")
        private val ACTIVE_START_KEY = longPreferencesKey("active_reading_start")
    }

}
data class ActiveReading(val bookId: Long, val startedAt: Long)