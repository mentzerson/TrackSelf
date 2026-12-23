package com.trackself.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.trackself.app.ui.theme.AppColorPalette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "trackself_prefs")

data class UserPrefsState(
    val isDarkMode: Boolean = true,
    val colorPalette: AppColorPalette = AppColorPalette.DEFAULT,
    val userName: String = "Mon profil",
    val stepGoal: Int = 10_000,
    val sleepGoalMinutes: Int = 480, // 8h00
    val targetWeightKg: Double? = null,
    val stepsImportPromptDismissed: Boolean = false,
    val restTimerSoundEnabled: Boolean = true
)

class UserPreferences(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val USER_NAME = stringPreferencesKey("user_name")
        val STEP_GOAL = intPreferencesKey("step_goal")
        val SLEEP_GOAL_MINUTES = intPreferencesKey("sleep_goal_minutes")
        val TARGET_WEIGHT_KG = doublePreferencesKey("target_weight_kg")
        val STEPS_IMPORT_PROMPT_DISMISSED = booleanPreferencesKey("steps_import_prompt_dismissed")
        val REST_TIMER_SOUND_ENABLED = booleanPreferencesKey("rest_timer_sound_enabled")
        val LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
    }

    val state: Flow<UserPrefsState> = context.dataStore.data.map { prefs ->
        UserPrefsState(
            isDarkMode = prefs[Keys.DARK_MODE] ?: true,
            colorPalette = AppColorPalette.fromId(prefs[Keys.COLOR_PALETTE]),
            userName = prefs[Keys.USER_NAME] ?: "Mon profil",
            stepGoal = prefs[Keys.STEP_GOAL] ?: 10_000,
            sleepGoalMinutes = prefs[Keys.SLEEP_GOAL_MINUTES] ?: 480,
            targetWeightKg = prefs[Keys.TARGET_WEIGHT_KG],
            stepsImportPromptDismissed = prefs[Keys.STEPS_IMPORT_PROMPT_DISMISSED] ?: false,
            restTimerSoundEnabled = prefs[Keys.REST_TIMER_SOUND_ENABLED] ?: true
        )
    }

    suspend fun setDarkMode(isDark: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = isDark }
    }

    suspend fun setColorPalette(palette: AppColorPalette) {
        context.dataStore.edit { it[Keys.COLOR_PALETTE] = palette.id }
    }

    suspend fun setUserName(name: String) {
        context.dataStore.edit { it[Keys.USER_NAME] = name.trim().ifEmpty { "Mon profil" } }
    }

    suspend fun setStepGoal(goal: Int) {
        context.dataStore.edit { it[Keys.STEP_GOAL] = goal.coerceIn(1_000, 50_000) }
    }

    suspend fun setSleepGoalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.SLEEP_GOAL_MINUTES] = minutes.coerceIn(240, 720) }
    }

    suspend fun setTargetWeight(weightKg: Double?) {
        context.dataStore.edit {
            when {
                weightKg == null -> it.remove(Keys.TARGET_WEIGHT_KG)
                weightKg.isFinite() && weightKg > 0.0 -> it[Keys.TARGET_WEIGHT_KG] = weightKg
                else -> Unit
            }
        }
    }

    suspend fun setStepsImportPromptDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[Keys.STEPS_IMPORT_PROMPT_DISMISSED] = dismissed }
    }

    suspend fun setRestTimerSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REST_TIMER_SOUND_ENABLED] = enabled }
    }

    suspend fun getLastUpdateCheckAt(): Long {
        return context.dataStore.data.map { it[Keys.LAST_UPDATE_CHECK_AT] ?: 0L }.first()
    }

    suspend fun setLastUpdateCheckAt(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_UPDATE_CHECK_AT] = timestampMs }
    }

    suspend fun getDismissedUpdateTag(): String? {
        return context.dataStore.data.map { it[Keys.DISMISSED_UPDATE_TAG] }.first()
    }

    suspend fun setDismissedUpdateTag(tag: String?) {
        context.dataStore.edit {
            if (tag.isNullOrBlank()) {
                it.remove(Keys.DISMISSED_UPDATE_TAG)
            } else {
                it[Keys.DISMISSED_UPDATE_TAG] = tag
            }
        }
    }
}
