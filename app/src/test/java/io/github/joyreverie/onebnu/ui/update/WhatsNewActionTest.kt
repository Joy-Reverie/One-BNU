package io.github.joyreverie.onebnu.ui.update

import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsNewActionTest {
    @Test
    fun `覆盖安装上来且没看过就弹`() {
        assertEquals(WhatsNewAction.SHOW, whatsNewAction(updated = true, allOn = false))
    }

    @Test
    fun `全新安装记为看过，下次更新不再弹`() {
        assertEquals(WhatsNewAction.MARK_READ, whatsNewAction(updated = false, allOn = false))
    }

    @Test
    fun `两项都已开启就没有可推荐的`() {
        assertEquals(WhatsNewAction.MARK_READ, whatsNewAction(updated = true, allOn = true))
    }

    @Test
    fun `查不到安装时间时不记已读，留到下次`() {
        assertEquals(WhatsNewAction.SKIP, whatsNewAction(updated = null, allOn = false))
    }
}
