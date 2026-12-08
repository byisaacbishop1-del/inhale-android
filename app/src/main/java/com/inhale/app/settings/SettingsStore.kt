package com.inhale.app.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Remembers the person's choices on this phone only (plain SharedPreferences, never backed up,
 * never sent anywhere). Values are Compose state, so the UI updates as soon as they change.
 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("inhale.settings", Context.MODE_PRIVATE)

    var sessionMinutes by mutableIntStateOf(
        prefs.getInt(KEY_MINUTES, DEFAULT_MINUTES).takeIf { it in SESSION_OPTIONS } ?: DEFAULT_MINUTES
    )
        private set

    var soundOn by mutableStateOf(prefs.getBoolean(KEY_SOUND, true))
        private set

    var hapticsOn by mutableStateOf(prefs.getBoolean(KEY_HAPTICS, true))
        private set

    var introOn by mutableStateOf(prefs.getBoolean(KEY_INTRO, true))
        private set

    fun updateSessionMinutes(minutes: Int) {
        if (minutes !in SESSION_OPTIONS) return
        sessionMinutes = minutes
        prefs.edit().putInt(KEY_MINUTES, minutes).apply()
    }

    fun updateSound(on: Boolean) {
        soundOn = on
        prefs.edit().putBoolean(KEY_SOUND, on).apply()
    }

    fun updateHaptics(on: Boolean) {
        hapticsOn = on
        prefs.edit().putBoolean(KEY_HAPTICS, on).apply()
    }

    fun updateIntro(on: Boolean) {
        introOn = on
        prefs.edit().putBoolean(KEY_INTRO, on).apply()
    }

    companion object {
        val SESSION_OPTIONS = listOf(1, 3, 5)
        const val DEFAULT_MINUTES = 3
        private const val KEY_MINUTES = "session_minutes"
        private const val KEY_SOUND = "sound_on"
        private const val KEY_HAPTICS = "haptics_on"
        private const val KEY_INTRO = "intro_on"
    }
}
