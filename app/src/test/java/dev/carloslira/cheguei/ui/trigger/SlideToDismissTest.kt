package dev.carloslira.cheguei.ui.trigger

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlideToDismissTest {

    @Test
    fun `isDismissThresholdReached returns false below 85 percent`() {
        assertFalse(isDismissThresholdReached(offsetPx = 0f, maxOffsetPx = 100f))
        assertFalse(isDismissThresholdReached(offsetPx = 84f, maxOffsetPx = 100f))
        assertFalse(isDismissThresholdReached(offsetPx = 84.9f, maxOffsetPx = 100f))
    }

    @Test
    fun `isDismissThresholdReached returns true at or above 85 percent`() {
        assertTrue(isDismissThresholdReached(offsetPx = 85f, maxOffsetPx = 100f))
        assertTrue(isDismissThresholdReached(offsetPx = 99f, maxOffsetPx = 100f))
        assertTrue(isDismissThresholdReached(offsetPx = 100f, maxOffsetPx = 100f))
    }

    @Test
    fun `isDismissThresholdReached returns false when maxOffsetPx is zero or negative`() {
        assertFalse(isDismissThresholdReached(offsetPx = 0f, maxOffsetPx = 0f))
        assertFalse(isDismissThresholdReached(offsetPx = 50f, maxOffsetPx = 0f))
        assertFalse(isDismissThresholdReached(offsetPx = 50f, maxOffsetPx = -10f))
    }
}
