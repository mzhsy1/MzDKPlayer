package org.mz.mzdkplayer.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.mz.mzdkplayer.data.model.DanmakuSettings
import org.mz.mzdkplayer.data.model.parseDanmakuBlockedWords

class DanmakuSettingsManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("danmaku_settings", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_IS_SWITCH_ENABLED = "is_switch_enabled"
        private const val KEY_SELECTED_RATIO = "selected_ratio"
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_TRANSPARENCY = "transparency"
        private const val KEY_SELECTED_TYPES = "selected_types"
        private const val KEY_SCROLL_SPEED_PERCENT = "scroll_speed_percent"
        private const val KEY_FIXED_DURATION_SECONDS = "fixed_duration_seconds"
        private const val KEY_TIME_OFFSET_MS = "time_offset_ms"
        private const val KEY_MERGE_DUPLICATES = "merge_duplicates"
        private const val KEY_BLOCKED_WORDS = "blocked_words"
    }

    // 手机端沿用原接口，只写自己管理的五项。
    fun saveSettings(
        isSwitchEnabled: Boolean,
        selectedRatio: String,
        fontSize: Int,
        transparency: Int,
        selectedTypes: Set<String>
    ) {
        prefs.edit {
            putCommonSettings(DanmakuSettings(isSwitchEnabled, selectedRatio, fontSize, transparency, selectedTypes))
        }
    }

    fun saveSettings(settings: DanmakuSettings) {
        val safe = settings.clamped()
        prefs.edit {
            putCommonSettings(safe)
            putInt(KEY_SCROLL_SPEED_PERCENT, safe.scrollSpeedPercent)
            putInt(KEY_FIXED_DURATION_SECONDS, safe.fixedDurationSeconds)
            putInt(KEY_TIME_OFFSET_MS, safe.timeOffsetMs)
            putBoolean(KEY_MERGE_DUPLICATES, safe.mergeDuplicates)
            // StringSet 不保证顺序，按行保存才能还原用户的编辑顺序。
            putString(KEY_BLOCKED_WORDS, safe.blockedWords.joinToString("\n"))
        }
    }

    private fun SharedPreferences.Editor.putCommonSettings(settings: DanmakuSettings) {
        putBoolean(KEY_IS_SWITCH_ENABLED, settings.isSwitchEnabled)
        putString(KEY_SELECTED_RATIO, settings.selectedRatio)
        putInt(KEY_FONT_SIZE, settings.fontSize)
        putInt(KEY_TRANSPARENCY, settings.transparency)
        putStringSet(KEY_SELECTED_TYPES, settings.selectedTypes)
    }

    fun loadSettings(): DanmakuSettings {
        val defaults = DanmakuSettings()
        return DanmakuSettings(
            isSwitchEnabled = prefs.getBoolean(KEY_IS_SWITCH_ENABLED, defaults.isSwitchEnabled),
            selectedRatio = prefs.getString(KEY_SELECTED_RATIO, null) ?: defaults.selectedRatio,
            fontSize = prefs.getInt(KEY_FONT_SIZE, defaults.fontSize),
            transparency = prefs.getInt(KEY_TRANSPARENCY, defaults.transparency),
            selectedTypes = prefs.getStringSet(KEY_SELECTED_TYPES, null)?.toSet() ?: defaults.selectedTypes,
            scrollSpeedPercent = prefs.getInt(KEY_SCROLL_SPEED_PERCENT, defaults.scrollSpeedPercent),
            fixedDurationSeconds = prefs.getInt(KEY_FIXED_DURATION_SECONDS, defaults.fixedDurationSeconds),
            timeOffsetMs = prefs.getInt(KEY_TIME_OFFSET_MS, defaults.timeOffsetMs),
            mergeDuplicates = prefs.getBoolean(KEY_MERGE_DUPLICATES, defaults.mergeDuplicates),
            blockedWords = parseDanmakuBlockedWords(prefs.getString(KEY_BLOCKED_WORDS, null).orEmpty()),
        ).clamped()
    }
}
