package io.github.joyreverie.onebnu.ui.glass

import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RimTest {
    @Test
    fun `长条的高光穿过短边，两条长边各自匀着亮`() {
        assertEquals(RimAxis.DOWN, RimAxis.of(Size(900f, 115f), 57.5f))
        assertEquals(RimAxis.ACROSS, RimAxis.of(Size(163f, 830f), 81.5f))
    }

    @Test
    fun `圆形仍从左上打光，卡片不论高矮都从上往下`() {
        assertEquals(RimAxis.DIAGONAL, RimAxis.of(Size(115f, 115f), 57.5f))
        assertEquals(RimAxis.DOWN, RimAxis.of(Size(1000f, 300f), 63f))
        assertEquals(RimAxis.DOWN, RimAxis.of(Size(500f, 1200f), 63f))
        assertEquals("方形小图标不是圆", RimAxis.DOWN, RimAxis.of(Size(120f, 120f), 36f))
    }

    @Test
    fun `过渡只落在圆角里`() {
        val (from, to) = rimStops(1000f, 60f)
        assertEquals(0.06f, from, 1e-4f)
        assertEquals(0.94f, to, 1e-4f)
        // 胶囊的两个圆角正好在中间接上，次序不能颠倒
        val (a, b) = rimStops(100f, 999f)
        assertTrue(a <= b)
        assertEquals(0.5f, a, 1e-4f)
        assertEquals(0.5f to 0.5f, rimStops(0f, 10f))
    }
}
