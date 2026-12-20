package io.github.joyreverie.onebnu.ui.profile

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class AvatarCropTest {
    @Test
    fun `滑杆两头正好是最小和最大倍数，来回换算不跑偏`() {
        assertEquals(MIN_ZOOM, zoomAt(0f), 1e-4f)
        assertEquals(MAX_ZOOM, zoomAt(1f), 1e-4f)
        assertEquals(2f, zoomAt(0.5f), 1e-4f)
        for (i in 0..10) assertEquals(i / 10f, fractionOf(zoomAt(i / 10f)), 1e-4f)
    }

    @Test
    fun `双指缩放时手指底下的那一点不动`() {
        val offset = Offset(30f, -12f)
        val focus = Offset(100f, 40f)
        val after = zoomAbout(offset, focus, 1.5f, Offset.Zero)
        // 图上那一点相对图片中心的距离放大 1.5 倍后，仍落在手指处
        assertEquals(focus.x, after.x + (focus.x - offset.x) * 1.5f, 1e-3f)
        assertEquals(focus.y, after.y + (focus.y - offset.y) * 1.5f, 1e-3f)
    }

    @Test
    fun `用滑杆缩放时画面中央不动`() {
        val after = zoomAbout(Offset(20f, 10f), Offset.Zero, 2f, Offset.Zero)
        assertEquals(40f, after.x, 1e-3f)
        assertEquals(20f, after.y, 1e-3f)
    }
}
