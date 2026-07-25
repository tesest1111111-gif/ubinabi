package com.gestureapp

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit test for ActionExecutor.
 *
 * Note: AppLauncher is passed as `null` cast to AppLauncher because:
 * 1. ActionExecutor only calls appLauncher methods for ASSISTANT and LAUNCH_APP(slot0)
 * 2. We avoid Android framework dependency in plain JUnit tests
 * If a future change causes ActionExecutor to use appLauncher more, this test will NPE
 * and the stub must be replaced with a proper mock.
 */
class ActionExecutorTest {

    private var lastGlobalAction = -1
    private var lastSwitchedApp = false

    @Suppress("UNCHECKED_CAST")
    private val noopAppLauncher = null as AppLauncher?

    private fun createExecutor(): ActionExecutor {
        lastGlobalAction = -1
        lastSwitchedApp = false

        return ActionExecutor(
            performGlobalAction = { actionId ->
                lastGlobalAction = actionId
                true
            },
            appLauncher = noopAppLauncher as AppLauncher,
            switchToPreviousApp = { lastSwitchedApp = true }
        )
    }

    @Test
    fun `resolveAction returns first action when not long triggered`() {
        val zone = TriggerZone(actions = listOf(ActionType.BACK, ActionType.HOME))
        val result = createExecutor().resolveAction(zone, longActionTriggered = false)
        assertEquals(ActionType.BACK, result)
    }

    @Test
    fun `resolveAction returns second action when long triggered`() {
        val zone = TriggerZone(actions = listOf(ActionType.BACK, ActionType.HOME))
        val result = createExecutor().resolveAction(zone, longActionTriggered = true)
        assertEquals(ActionType.HOME, result)
    }

    @Test
    fun `resolveAction falls back to first action if slot 1 missing`() {
        val zone = TriggerZone(actions = listOf(ActionType.NOTIFY))
        val result = createExecutor().resolveAction(zone, longActionTriggered = true)
        assertEquals(ActionType.NOTIFY, result)
    }

    @Test
    fun `resolveAction returns null for empty actions`() {
        val zone = TriggerZone(actions = emptyList())
        assertNull(createExecutor().resolveAction(zone, longActionTriggered = false))
        assertNull(createExecutor().resolveAction(zone, longActionTriggered = true))
    }

    @Test
    fun `BACK triggers global action 1`() {
        createExecutor().executeAction(ActionType.BACK, TriggerZone(), 0)
        assertEquals(1, lastGlobalAction)
    }

    @Test
    fun `HOME triggers global action 2`() {
        createExecutor().executeAction(ActionType.HOME, TriggerZone(), 0)
        assertEquals(2, lastGlobalAction)
    }

    @Test
    fun `RECENT triggers global action 3`() {
        createExecutor().executeAction(ActionType.RECENT, TriggerZone(), 0)
        assertEquals(3, lastGlobalAction)
    }

    @Test
    fun `APP_SWITCH triggers global action 3`() {
        createExecutor().executeAction(ActionType.APP_SWITCH, TriggerZone(), 0)
        assertEquals(3, lastGlobalAction)
    }

    @Test
    fun `NOTIFY triggers global action 4`() {
        createExecutor().executeAction(ActionType.NOTIFY, TriggerZone(), 0)
        assertEquals(4, lastGlobalAction)
    }

    @Test
    fun `LAST_APP triggers app switch`() {
        createExecutor().executeAction(ActionType.LAST_APP, TriggerZone(), 0)
        assertTrue(lastSwitchedApp)
    }

    @Test
    fun `LAUNCH_APP with empty packages does nothing`() {
        createExecutor().executeAction(ActionType.LAUNCH_APP, TriggerZone(), 0)
        assertEquals(-1, lastGlobalAction)
        assertFalse(lastSwitchedApp)
    }

    @Test
    fun `LAUNCH_APP in slot 1 does nothing via ActionExecutor`() {
        createExecutor().executeAction(ActionType.LAUNCH_APP, TriggerZone(), 1)
        assertEquals(-1, lastGlobalAction)
    }

    @Test
    fun `most action types execute without exception`() {
        val excluded = setOf(ActionType.ASSISTANT, ActionType.LAUNCH_APP)
        for (action in ActionType.entries) {
            if (action in excluded) continue
            createExecutor().executeAction(action, TriggerZone(), 0)
        }
    }
}
