package io.github.joyreverie.onebnu.ui.glass

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaterStateTest {

    @Test
    fun calmsDownAfterTheRippleFades() {
        val water = WaterState()
        assertFalse(water.lively)
        water.touch(Offset(10f, 20f))
        assertTrue(water.lively)
        repeat(300) { water.advance(1 / 120f) }
        // 散尽后必须回到静止，否则课表会一直重绘
        assertFalse(water.lively)
        assertEquals(0f, water.energy, 0f)
    }

    @Test
    fun stillStopsTheRippleAtOnce() {
        val water = WaterState()
        water.touch(Offset(10f, 20f))
        water.still()
        assertFalse(water.lively)
        assertEquals(0f, water.energy, 0f)
    }

    @Test
    fun rippleFadesToExactlyZero() {
        assertEquals(0f, WaterState.fade(WaterState.LIFE), 0f)
        assertTrue(WaterState.fade(WaterState.LIFE - 0.01f) < 0.01f)
        assertTrue(WaterState.fade(0f) > 0.9f)
    }

    @Test
    fun keepsOnlyTheNewestDrops() {
        val water = WaterState()
        repeat(20) { water.touch(Offset(it.toFloat(), 0f)) }
        val out = FloatArray(WaterState.MAX_DROPS * 4)
        water.fill(out)
        assertEquals(14f, out[0], 0f)
        assertEquals(19f, out[(WaterState.MAX_DROPS - 1) * 4], 0f)
    }
}
