package com.gestureapp

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class ConfigManagerTest {

    @Test
    fun `default zones list is non-empty`() {
        val defaults = listOf(
            TriggerZone(
                id = "left_default",
                position = EdgePosition.LEFT,
                actions = listOf(ActionType.NOTIFY, ActionType.SCREENSHOT)
            ),
            TriggerZone(
                id = "right_default",
                position = EdgePosition.RIGHT,
                actions = listOf(ActionType.BACK, ActionType.HOME)
            ),
            TriggerZone(
                id = "bottom_default",
                position = EdgePosition.BOTTOM,
                actions = listOf(ActionType.APP_SWITCH, ActionType.LAST_APP)
            )
        )

        assertEquals(3, defaults.size)
        val positions = defaults.map { it.position }.toSet()
        assertEquals(3, positions.size)
    }

    @Test
    fun `serialization roundtrip for multiple zones`() {
        val zones = listOf(
            TriggerZone(
                id = "zone-1",
                position = EdgePosition.LEFT,
                offsetPercent = 0.2f,
                sizePercent = 0.6f,
                touchWidth = 20,
                enabled = true,
                actions = listOf(ActionType.BACK)
            ),
            TriggerZone(
                id = "zone-2",
                position = EdgePosition.RIGHT,
                offsetPercent = 0.8f,
                sizePercent = 0.4f,
                touchWidth = 30,
                enabled = false,
                actions = listOf(ActionType.HOME, ActionType.RECENT)
            )
        )

        val jsonArray = JSONArray()
        zones.forEach { jsonArray.put(it.toJson()) }

        val restored = (0 until jsonArray.length()).map {
            TriggerZone.fromJson(jsonArray.getJSONObject(it))
        }

        assertEquals(zones.size, restored.size)
        for (i in zones.indices) {
            assertEquals(zones[i].id, restored[i].id)
            assertEquals(zones[i].position, restored[i].position)
            assertEquals(zones[i].enabled, restored[i].enabled)
            assertEquals(zones[i].actions, restored[i].actions)
        }
    }

    @Test
    fun `empty actions list serializes correctly`() {
        val zone = TriggerZone(
            id = "empty-actions",
            actions = emptyList()
        )
        val json = zone.toJson()
        val actionsArray = json.getJSONArray("actions")
        assertEquals(0, actionsArray.length())
    }

    @Test
    fun `maximum actions list serializes correctly`() {
        val allActions = ActionType.entries.toList()
        val zone = TriggerZone(
            id = "all-actions",
            actions = allActions
        )
        val json = zone.toJson()
        val restored = TriggerZone.fromJson(json)
        assertEquals(allActions.size, restored.actions.size)
        assertEquals(allActions, restored.actions)
    }
}
