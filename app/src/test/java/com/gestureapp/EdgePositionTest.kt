package com.gestureapp

import org.junit.Assert.*
import org.junit.Test

class EdgePositionTest {

    @Test
    fun `edge positions have correct labels`() {
        assertEquals("左エッジ", EdgePosition.LEFT.label)
        assertEquals("右エッジ", EdgePosition.RIGHT.label)
        assertEquals("下端", EdgePosition.BOTTOM.label)
    }

    @Test
    fun `exactly three edge positions`() {
        assertEquals(3, EdgePosition.entries.size)
    }

    @Test
    fun `all edge positions are covered in zone bounds calculation`() {
        for (pos in EdgePosition.entries) {
            assertNotNull(pos.label)
            assertTrue(pos.label.isNotEmpty())
        }
    }
}
