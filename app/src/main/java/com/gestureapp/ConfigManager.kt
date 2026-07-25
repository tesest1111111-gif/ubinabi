package com.gestureapp

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class ConfigManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveTriggerZones(zones: List<TriggerZone>) {
        val jsonArray = JSONArray()
        zones.forEach { jsonArray.put(it.toJson()) }
        prefs.edit().putString(KEY_TRIGGER_ZONES, jsonArray.toString()).apply()
    }

    fun loadTriggerZones(): List<TriggerZone> {
        val json = prefs.getString(KEY_TRIGGER_ZONES, null) ?: return getDefaultZones()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { TriggerZone.fromJson(array.getJSONObject(it)) }
        } catch (e: Exception) {
            getDefaultZones()
        }
    }

    fun saveVibrationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VIBRATION, enabled).apply()
    }

    fun isVibrationEnabled(): Boolean = prefs.getBoolean(KEY_VIBRATION, true)

    fun saveLongSwipeThreshold(threshold: Float) {
        prefs.edit().putFloat(KEY_LONG_SWIPE_THRESHOLD, threshold.coerceIn(0.2f, 0.8f)).apply()
    }

    fun getLongSwipeThreshold(): Float =
        prefs.getFloat(KEY_LONG_SWIPE_THRESHOLD, 0.35f).coerceIn(0.2f, 0.8f)

    fun saveAccentColor(color: Int) {
        prefs.edit().putInt(KEY_ACCENT_COLOR, color).apply()
    }

    fun getAccentColor(): Int = prefs.getInt(KEY_ACCENT_COLOR, 0xA050A0FF.toInt())

    private fun getDefaultZones(): List<TriggerZone> {
        return listOf(
            TriggerZone(
                id = "left_default",
                position = EdgePosition.LEFT,
                offsetPercent = 0.5f,
                sizePercent = 0.4f,
                actions = listOf(ActionType.NOTIFY, ActionType.SCREENSHOT)
            ),
            TriggerZone(
                id = "right_default",
                position = EdgePosition.RIGHT,
                offsetPercent = 0.5f,
                sizePercent = 0.4f,
                actions = listOf(ActionType.BACK, ActionType.HOME)
            ),
            TriggerZone(
                id = "bottom_default",
                position = EdgePosition.BOTTOM,
                offsetPercent = 0.5f,
                sizePercent = 0.3f,
                actions = listOf(ActionType.APP_SWITCH, ActionType.LAST_APP)
            )
        )
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "gesture_config"
        private const val KEY_TRIGGER_ZONES = "trigger_zones"
        private const val KEY_VIBRATION = "vibration"
        private const val KEY_LONG_SWIPE_THRESHOLD = "long_swipe_threshold"
        private const val KEY_ACCENT_COLOR = "accent_color"
    }
}
