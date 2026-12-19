package io.github.joyreverie.onebnu.ui.theme

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenInfoTest {
    @Test
    fun `平板横屏分两栏，竖屏和手机不分`() {
        assertTrue(ScreenInfo(WindowWidthSizeClass.Expanded, 1280, 800).twoPane)
        assertFalse(ScreenInfo(WindowWidthSizeClass.Medium, 800, 1280).twoPane)
        assertFalse(ScreenInfo(WindowWidthSizeClass.Expanded, 900, 1400).twoPane)
        assertFalse(ScreenInfo(WindowWidthSizeClass.Compact, 411, 914).twoPane)
    }

    @Test
    fun `玻璃侧栏让出宽度后档位不变`() {
        assertTrue(ScreenInfo(WindowWidthSizeClass.Expanded, 1280, 800).shrunkBy(86).twoPane)
    }
}
