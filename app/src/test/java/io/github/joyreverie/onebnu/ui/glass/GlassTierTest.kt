package io.github.joyreverie.onebnu.ui.glass

import org.junit.Assert.assertEquals
import org.junit.Test

class GlassTierTest {

    /** 着色器只有 Android 13 起才有，Android 11 及以下连模糊都没有；选错一档就是直接崩溃。 */
    @Test
    fun `按系统版本选玻璃档位`() {
        assertEquals(GlassTier.PLAIN, GlassTier.pick(sdk = 26, lowRam = false))
        assertEquals(GlassTier.PLAIN, GlassTier.pick(sdk = 30, lowRam = false))
        assertEquals(GlassTier.BLUR, GlassTier.pick(sdk = 31, lowRam = false))
        assertEquals(GlassTier.BLUR, GlassTier.pick(sdk = 32, lowRam = false))
        assertEquals(GlassTier.REFRACT, GlassTier.pick(sdk = 33, lowRam = false))
        assertEquals(GlassTier.REFRACT, GlassTier.pick(sdk = 36, lowRam = false))
    }

    @Test
    fun `低内存设备不做实时模糊`() {
        assertEquals(GlassTier.PLAIN, GlassTier.pick(sdk = 36, lowRam = true))
    }
}
