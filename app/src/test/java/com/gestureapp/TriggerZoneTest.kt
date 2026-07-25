package com.gestureapp

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class TriggerZoneTest {

    private fun createJson(
        id: String = "test-id",
        position: String = "LEFT",
        offsetPercent: Double = 0.5,
        sizePercent: Double = 0.3,
        touchWidth: Int = 22,
        enabled: Boolean = true,
        actions: List<String> = listOf("BACK")
    ): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("position", position)
            put("offsetPercent", offsetPercent)
            put("sizePercent", sizePercent)
            put("touchWidth", touchWidth)
            put("enabled", enabled)
            put("actions", org.json.JSONArray(actions))
        }
    }

    @Test
    fun `toJson and fromJson roundtrip preserves all fields`() {
        val original = TriggerZone(
            id = "test-id-123",
            position = EdgePosition.LEFT,
            offsetPercent = 0.3f,
            sizePercent = 0.5f,
            touchWidth = 30,
            enabled = false,
            actions = listOf(ActionType.HOME, ActionType.NOTIFY, ActionType.SCREENSHOT)
        )

        val json = original.toJson()
        val restored = TriggerZone.fromJson(json)

        assertEquals(original.id, restored.id)
        assertEquals(original.position, restored.position)
        assertEquals(original.offsetPercent, restored.offsetPercent, 0.001f)
        assertEquals(original.sizePercent, restored.sizePercent, 0.001f)
        assertEquals(original.touchWidth, restored.touchWidth)
        assertEquals(original.enabled, restored.enabled)
        assertEquals(original.actions, restored.actions)
    }

    @Test
    fun `toJson produces valid JSON with expected keys`() {
        val zone = TriggerZone(
            id = "abc",
            position = EdgePosition.BOTTOM,
            actions = listOf(ActionType.BACK)
        )
        val json = zone.toJson()

        assertTrue(json.has("id"))
        assertTrue(json.has("position"))
        assertTrue(json.has("offsetPercent"))
        assertTrue(json.has("sizePercent"))
        assertTrue(json.has("touchWidth"))
        assertTrue(json.has("enabled"))
        assertTrue(json.has("actions"))
        assertEquals("abc", json.getString("id"))
        assertEquals("BOTTOM", json.getString("position"))
    }

    @Test
    fun `fromJson handles missing optional fields gracefully`() {
        val json = createJson(id = "test", position = "RIGHT")
        val zone = TriggerZone.fromJson(json)
        assertEquals(22, zone.touchWidth)
    }

    @Test
    fun `fromJson with all action types`() {
        for (action in ActionType.entries) {
            val json = createJson(
                id = "test-${action.name}",
                actions = listOf(action.name)
            )
            val zone = TriggerZone.fromJson(json)
            assertEquals(1, zone.actions.size)
            assertEquals(action, zone.actions[0])
        }
    }

    @Test
    fun `default zone has valid values`() {
        val zone = TriggerZone()
        assertEquals(EdgePosition.RIGHT, zone.position)
        assertEquals(0.5f, zone.offsetPercent, 0.001f)
        assertEquals(0.3f, zone.sizePercent, 0.001f)
        assertTrue(zone.touchWidth > 0)
        assertTrue(zone.enabled)
        assertTrue(zone.actions.isNotEmpty())
    }
}
