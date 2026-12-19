package io.github.joyreverie.onebnu.ui.glass

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftBlurTest {

    @Test
    fun flatColourStaysTheSame() {
        val px = IntArray(12 * 7) { 0xFF336699.toInt() }
        SoftBlur.blur(px, 12, 7, 3)
        assertArrayEquals(IntArray(12 * 7) { 0xFF336699.toInt() }, px)
    }

    @Test
    fun hardEdgeBecomesAMonotonicRamp() {
        val w = 40
        val px = IntArray(w * 5) { if (it % w < w / 2) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        SoftBlur.blur(px, w, 5, 3)
        val row = (0 until w).map { px[2 * w + it] and 0xFF }
        assertEquals(0, row.first())
        assertEquals(255, row.last())
        assertTrue(row.zipWithNext().all { (a, b) -> a <= b })
        assertTrue(row[w / 2] in 100..200)
    }

    @Test
    fun radiusLargerThanTheImageIsSafe() {
        val px = intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt())
        SoftBlur.blur(px, 2, 1, 9)
        assertTrue(px.all { it ushr 24 == 0xFF })
    }
}
