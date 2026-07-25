package com.gestureapp

import org.json.JSONArray
import org.json.JSONObject

enum class EdgePosition(val label: String) {
    LEFT("左エッジ"),
    RIGHT("右エッジ"),
    BOTTOM("下端")
}

enum class ActionType(val label: String, val symbol: String) {
    BACK("戻る", "◀"),
    HOME("ホーム", "⌂"),
    RECENT("最近", "▦"),
    APP_SWITCH("アプリ切替", "⇄"),
    NOTIFY("通知", "♪"),
    SCREENSHOT("スクリーンショット", "◈"),
    LAST_APP("直前のアプリ", "⇄"),
    LOCK_SCREEN("スリープ", "⏻"),
    LAUNCH_APP("アプリ起動", "◎"),
    ASSISTANT("アシスタント", "☆"),
    QUICK_SETTINGS("クイック設定", "≡");
}

data class TriggerZone(
    val id: String = java.util.UUID.randomUUID().toString(),
    val position: EdgePosition = EdgePosition.RIGHT,
    val offsetPercent: Float = 0.5f,
    val sizePercent: Float = 0.3f,
    val touchWidth: Int = 22,   // detection strip width in dp
    val enabled: Boolean = true,
    val actions: List<ActionType> = listOf(ActionType.BACK, ActionType.HOME),
    val appPackages: List<String> = emptyList(),  // up to 6 packages for LAUNCH_APP grid (slot 1)
    val appShortcutIds: List<String> = emptyList(),  // shortcut IDs, parallel to appPackages
    val slot0AppPackage: String = "",   // single app for LAUNCH_APP in slot 0
    val slot0AppShortcutId: String = "", // optional shortcut for slot 0 app
    val holdDurationMs: Int? = null  // null = use default (200ms)
) {
    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("position", position.name)
            put("offsetPercent", offsetPercent.toDouble())
            put("sizePercent", sizePercent.toDouble())
            put("touchWidth", touchWidth)
            put("enabled", enabled)
            put("actions", JSONArray(actions.map { it.name }))
            put("appPackages", JSONArray(appPackages))
            put("appShortcutIds", JSONArray(appShortcutIds))
            if (slot0AppPackage.isNotEmpty()) put("slot0AppPackage", slot0AppPackage)
            if (slot0AppShortcutId.isNotEmpty()) put("slot0AppShortcutId", slot0AppShortcutId)
            holdDurationMs?.let { put("holdDurationMs", it) }
        }
    }

    companion object {
        fun fromJson(json: JSONObject): TriggerZone {
            return TriggerZone(
                id = json.getString("id"),
                position = EdgePosition.valueOf(json.getString("position")),
                offsetPercent = json.getDouble("offsetPercent").toFloat(),
                sizePercent = json.getDouble("sizePercent").toFloat(),
                touchWidth = json.optInt("touchWidth", 22),
                enabled = json.getBoolean("enabled"),
                actions = (0 until json.getJSONArray("actions").length()).mapNotNull {
                    try { ActionType.valueOf(json.getJSONArray("actions").getString(it)) }
                    catch (_: IllegalArgumentException) { null }
                }.ifEmpty { listOf(ActionType.BACK) },
                appPackages = (0 until (json.optJSONArray("appPackages")?.length() ?: 0)).map { i ->
                    json.getJSONArray("appPackages").getString(i)
                },
                appShortcutIds = (0 until (json.optJSONArray("appShortcutIds")?.length() ?: 0)).map { i ->
                    json.getJSONArray("appShortcutIds").getString(i)
                },
                slot0AppPackage = json.optString("slot0AppPackage", ""),
                slot0AppShortcutId = json.optString("slot0AppShortcutId", ""),
                holdDurationMs = if (json.has("holdDurationMs")) json.getInt("holdDurationMs") else null
            )
        }
    }
}
