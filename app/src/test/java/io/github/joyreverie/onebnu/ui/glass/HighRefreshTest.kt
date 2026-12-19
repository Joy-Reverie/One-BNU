package io.github.joyreverie.onebnu.ui.glass

import org.junit.Assert.assertEquals
import org.junit.Test

class HighRefreshTest {
    private val fhd60 = ModeSpec(1, 1080, 2400, 60f)
    private val fhd120 = ModeSpec(2, 1080, 2400, 120f)
    private val qhd144 = ModeSpec(3, 1440, 3200, 144f)

    @Test
    fun `挑当前分辨率下最快的一档，不为刷新率改分辨率`() {
        assertEquals(2, fastest(fhd60, listOf(fhd60, fhd120, qhd144)))
        assertEquals(2, fastest(fhd120, listOf(fhd60, fhd120, qhd144)))
    }

    @Test
    fun `只有一档时不指定`() {
        assertEquals(0, fastest(fhd60, listOf(fhd60)))
        assertEquals(0, fastest(fhd60, listOf(fhd60, qhd144)))
        assertEquals(0, fastest(fhd60, emptyList()))
    }
}
