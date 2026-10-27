package com.usaginoyami.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingHeatTest {
    @Test fun fastTypingHeatsUp() = assertEquals(0.25f, TypingHeat.bump(0f, 100), 0.0001f)
    @Test fun mediumTypingHeatsLess() = assertEquals(0.12f, TypingHeat.bump(0f, 300), 0.0001f)
    @Test fun slowTypingDoesNotHeat() = assertEquals(0f, TypingHeat.bump(0f, 900), 0.0001f)
    @Test fun heatIsCappedAtOne() = assertEquals(1f, TypingHeat.bump(0.9f, 50), 0.0001f)
    @Test fun burstReachesFullHeat() {
        var h = 0f
        repeat(4) { h = TypingHeat.bump(h, 120) }
        assertEquals(1f, h, 0.0001f)
    }
    @Test fun coolsDownToZero() {
        assertEquals(0f, TypingHeat.cool(1f, 1500f), 0.0001f)
        assertEquals(0f, TypingHeat.cool(0.1f, 5000f), 0.0001f)
        assertTrue(TypingHeat.cool(1f, 500f) in 0.6f..0.7f)
    }
}
