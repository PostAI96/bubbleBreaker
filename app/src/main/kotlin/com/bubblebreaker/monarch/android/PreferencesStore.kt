package com.bubblebreaker.monarch.android

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import com.bubblebreaker.monarch.core.BreakerSet
import com.bubblebreaker.monarch.core.CoordinateFormat
import com.bubblebreaker.monarch.core.DisplayMode
import com.bubblebreaker.monarch.core.GameMode
import com.bubblebreaker.monarch.core.GameSettings
import com.bubblebreaker.monarch.core.GridPreset
import com.bubblebreaker.monarch.core.ModeStats
import com.bubblebreaker.monarch.core.SoundTheme
import com.bubblebreaker.monarch.core.SpeechOrder
import com.bubblebreaker.monarch.core.StatsTracker

class PreferencesStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSettings(): GameSettings {
        val defaultDisplayMode = if (Build.MODEL.contains("Monarch", ignoreCase = true)) {
            DisplayMode.MONARCH_BRAILLE
        } else {
            DisplayMode.STANDARD_MOBILE
        }
        return GameSettings(
            gameMode = enumByName(prefs.getString(KEY_GAME_MODE, null), GameMode.STANDARD),
            playSounds = prefs.getBoolean(KEY_PLAY_SOUNDS, true),
            soundTheme = enumByName(prefs.getString(KEY_SOUND_THEME, null), SoundTheme.POCKET_PC_2003),
            confirmEndGame = prefs.getBoolean(KEY_CONFIRM_END_GAME, false),
            displayBursts = prefs.getBoolean(KEY_DISPLAY_BURSTS, true),
            guestMode = prefs.getBoolean(KEY_GUEST_MODE, false),
            breakerSet = enumByName(prefs.getString(KEY_BREAKER_SET, null), BreakerSet.COLORFUL),
            displayMode = enumByName(prefs.getString(KEY_DISPLAY_MODE, null), defaultDisplayMode),
            gridPreset = enumByName(prefs.getString(KEY_GRID_PRESET, null), GridPreset.MONARCH_NATIVE),
            coordinateFormat = enumByName(
                prefs.getString(KEY_COORDINATE_FORMAT, null),
                CoordinateFormat.ROW_COL
            ),
            speechOrder = enumByName(
                prefs.getString(KEY_SPEECH_ORDER, null),
                SpeechOrder.COLOR_FIRST
            ),
            speakCoordsOnSelect = prefs.getBoolean(KEY_SPEAK_COORDS_ON_SELECT, true),
            showCursorPin = prefs.getBoolean(KEY_SHOW_CURSOR_PIN, true),
            singleTapPop = prefs.getBoolean(KEY_SINGLE_TAP_POP, false)
        )
    }

    fun saveSettings(settings: GameSettings) {
        prefs.edit()
            .putString(KEY_GAME_MODE, settings.gameMode.name)
            .putBoolean(KEY_PLAY_SOUNDS, settings.playSounds)
            .putString(KEY_SOUND_THEME, settings.soundTheme.name)
            .putBoolean(KEY_CONFIRM_END_GAME, settings.confirmEndGame)
            .putBoolean(KEY_DISPLAY_BURSTS, settings.displayBursts)
            .putBoolean(KEY_GUEST_MODE, settings.guestMode)
            .putString(KEY_BREAKER_SET, settings.breakerSet.name)
            .putString(KEY_DISPLAY_MODE, settings.displayMode.name)
            .putString(KEY_GRID_PRESET, settings.gridPreset.name)
            .putString(KEY_COORDINATE_FORMAT, settings.coordinateFormat.name)
            .putString(KEY_SPEECH_ORDER, settings.speechOrder.name)
            .putBoolean(KEY_SPEAK_COORDS_ON_SELECT, settings.speakCoordsOnSelect)
            .putBoolean(KEY_SHOW_CURSOR_PIN, settings.showCursorPin)
            .putBoolean(KEY_SINGLE_TAP_POP, settings.singleTapPop)
            .apply()
    }

    fun loadStats(): StatsTracker {
        val map = GameMode.entries.associateWith { mode ->
            val prefix = "stats_${mode.name}_"
            ModeStats(
                gamesPlayed = prefs.getInt("${prefix}games", 0),
                totalScore = prefs.getLong("${prefix}total", 0L),
                highScore = prefs.getInt("${prefix}high", 0)
            )
        }
        return StatsTracker(map)
    }

    fun saveStats(stats: StatsTracker) {
        val editor = prefs.edit()
        for (mode in GameMode.entries) {
            val s = stats.get(mode)
            val prefix = "stats_${mode.name}_"
            editor.putInt("${prefix}games", s.gamesPlayed)
            editor.putLong("${prefix}total", s.totalScore)
            editor.putInt("${prefix}high", s.highScore)
        }
        editor.apply()
    }

    private inline fun <reified T : Enum<T>> enumByName(name: String?, defaultValue: T): T {
        if (name == null) return defaultValue
        return enumValues<T>().firstOrNull { it.name == name } ?: defaultValue
    }

    companion object {
        private const val PREFS_NAME = "bubble_breaker_prefs"
        private const val KEY_GAME_MODE = "game_mode"
        private const val KEY_PLAY_SOUNDS = "play_sounds"
        private const val KEY_SOUND_THEME = "sound_theme"
        private const val KEY_CONFIRM_END_GAME = "confirm_end_game"
        private const val KEY_DISPLAY_BURSTS = "display_bursts"
        private const val KEY_GUEST_MODE = "guest_mode"
        private const val KEY_BREAKER_SET = "breaker_set"
        private const val KEY_DISPLAY_MODE = "display_mode"
        private const val KEY_GRID_PRESET = "grid_preset"
        private const val KEY_COORDINATE_FORMAT = "coordinate_format"
        private const val KEY_SPEECH_ORDER = "speech_order"
        private const val KEY_SPEAK_COORDS_ON_SELECT = "speak_coords_on_select"
        private const val KEY_SHOW_CURSOR_PIN = "show_cursor_pin"
        private const val KEY_SINGLE_TAP_POP = "single_tap_pop"
    }
}
