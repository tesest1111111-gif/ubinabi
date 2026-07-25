package com.gestureapp

import org.junit.Assert.*
import org.junit.Test

class ActionTypeTest {

    @Test
    fun `every action type has a non-empty label`() {
        for (action in ActionType.entries) {
            assertTrue(
                "ActionType.${action.name} has empty label",
                action.label.isNotBlank()
            )
        }
    }

    @Test
    fun `every action type has a non-empty symbol`() {
        for (action in ActionType.entries) {
            assertTrue(
                "ActionType.${action.name} has empty symbol",
                action.symbol.isNotBlank()
            )
        }
    }

    @Test
    fun `action type names are unique`() {
        val names = ActionType.entries.map { it.name }
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun `action type labels are unique`() {
        val labels = ActionType.entries.map { it.label }
        assertEquals(labels.size, labels.toSet().size)
    }
}
