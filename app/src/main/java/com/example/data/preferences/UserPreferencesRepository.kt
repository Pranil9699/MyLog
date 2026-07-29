package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore by preferencesDataStore(name = "user_settings")

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

class UserPreferencesRepository(private val context: Context) {

    private object PreferencesKeys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val CURRENT_USER_ID = stringPreferencesKey("current_user_id")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_FIRST_NAME = stringPreferencesKey("user_first_name")
        val USER_LAST_NAME = stringPreferencesKey("user_last_name")
        val USER_AVATAR = stringPreferencesKey("user_avatar")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val modeName = prefs[PreferencesKeys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        try {
            ThemeMode.valueOf(modeName)
        } catch (e: Exception) {
            ThemeMode.SYSTEM
        }
    }

    val isLoggedIn: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.IS_LOGGED_IN] ?: false
    }

    val currentUserId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.CURRENT_USER_ID] ?: ""
    }

    val userEmail: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.USER_EMAIL] ?: ""
    }

    val userFirstName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.USER_FIRST_NAME] ?: "Alex"
    }

    val userLastName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.USER_LAST_NAME] ?: "Morgan"
    }

    val userAvatar: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[PreferencesKeys.USER_AVATAR] ?: "😊"
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.THEME_MODE] = mode.name
        }
    }

    suspend fun saveUserSession(
        userId: String,
        email: String,
        firstName: String,
        lastName: String,
        avatar: String = "😊"
    ) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.IS_LOGGED_IN] = true
            prefs[PreferencesKeys.CURRENT_USER_ID] = userId
            prefs[PreferencesKeys.USER_EMAIL] = email
            prefs[PreferencesKeys.USER_FIRST_NAME] = firstName
            prefs[PreferencesKeys.USER_LAST_NAME] = lastName
            prefs[PreferencesKeys.USER_AVATAR] = avatar
        }
    }

    suspend fun updateUserProfile(firstName: String, lastName: String, avatar: String) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.USER_FIRST_NAME] = firstName
            prefs[PreferencesKeys.USER_LAST_NAME] = lastName
            prefs[PreferencesKeys.USER_AVATAR] = avatar
        }
    }

    suspend fun logout() {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.IS_LOGGED_IN] = false
            prefs[PreferencesKeys.CURRENT_USER_ID] = ""
            prefs[PreferencesKeys.USER_EMAIL] = ""
            prefs[PreferencesKeys.USER_FIRST_NAME] = ""
            prefs[PreferencesKeys.USER_LAST_NAME] = ""
        }
    }
}
